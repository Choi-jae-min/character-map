package com.example.charactermap.service;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Affiliation;
import com.example.charactermap.domain.CharacterCard;
import com.example.charactermap.domain.MapOp;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.RelationLine;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.live.Hub;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.CardPhotos;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.OpRepository;
import com.example.charactermap.web.dto.AffiliationDto;
import com.example.charactermap.web.dto.CardDto;
import com.example.charactermap.web.dto.Op;
import com.example.charactermap.web.dto.RelationDto;
import com.example.charactermap.web.dto.SnapshotSummary;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 한 줄 단위 편집 (정책 5장 실시간 동시 편집).
 * 1. 관계도 행을 잠근다 → 순서는 서버가 정한다 (한 번에 하나씩).
 * 2. 같은 사람이 같은 clientOpId를 또 보내면 저장해 둔 결과를 그대로 돌려준다.
 * 3. rev가 다르면 저장하지 않고 409 CONFLICT (mine, theirs, by).
 * 4. 적용하고 관계도 version을 1 올려 map_op에 남긴다.
 * 5. DB 저장이 끝난 뒤에만 다른 멤버에게 알린다.
 * 카드 위치는 rev를 보지 않는다. 마지막으로 받은 위치가 최종 위치다.
 */
@Service
@Transactional
public class OpService {
    /** 다시 연결할 때 한 번에 돌려줄 최대 연산 수. 넘으면 화면이 전체를 다시 불러온다. */
    public static final int REPLAY_MAX = 500;
    private static final Pattern KIND = Pattern.compile("one|both|none");
    private static final Pattern STATUS = Pattern.compile("open|secret|ended");
    private static final Pattern COLOR = Pattern.compile("[a-z]+|#[0-9a-fA-F]{6}");
    private static final int MAX_PHOTO_BYTES = com.example.charactermap.web.BodyLimit.PHOTO_MAX;

    private final MapRepository maps;
    private final OpRepository ops;
    private final AccountRepository accounts;
    private final AccessGuard guard;
    private final EntityManager em;
    private final JsonMapper json;
    private final Hub hub;
    private final CardPhotos photos;

    public OpService(MapRepository maps, OpRepository ops, AccountRepository accounts, AccessGuard guard, EntityManager em,
                     JsonMapper json, Hub hub, CardPhotos photos) {
        this.photos = photos;
        this.maps = maps;
        this.ops = ops;
        this.accounts = accounts;
        this.guard = guard;
        this.em = em;
        this.json = json;
        this.hub = hub;
    }

    /** 적용한 결과(알림과 같은 JSON). */
    public String apply(Long mapId, Long userId, String username, Op op) {
        guard.edit(mapId);
        return applyAs(mapId, userId, username, op);
    }

    /** 권한 확인 없이 (예시 데이터 넣기용). 화면 요청은 apply로만. */
    public String applyAs(Long mapId, Long userId, String username, Op op) {
        if (op == null) throw new BadRequestException("연산이 비어 있어요.");
        String cid = op.clientOpId();
        if (cid == null || cid.isBlank() || cid.length() > 64) throw new BadRequestException("clientOpId가 필요해요 (64자까지).");
        RelMap m = lock(mapId);
        var done = ops.findByMapIdAndAccountIdAndClientOpId(mapId, userId, cid);
        if (done.isPresent()) return done.get().getBody();
        Result r = run(m, op.type() == null ? "" : op.type(), op);
        return record(m, userId, username, cid, op.type(), r);
    }

    /** 사진은 따로 올리지만(바이너리) 연산 기록과 알림은 똑같이 남긴다. */
    public int photo(Long snapshotId, String name, byte[] bytes, String type, Long userId, String username) {
        if (bytes != null) {
            if (bytes.length == 0) throw new BadRequestException("이미지가 비어 있어요.");
            if (bytes.length > MAX_PHOTO_BYTES) throw new ApiError(HttpStatus.CONTENT_TOO_LARGE, "TOO_LARGE", "이미지가 너무 커요 (2MB까지).");
            if (type == null || !type.startsWith("image/")) throw new BadRequestException("이미지 파일만 올릴 수 있어요.");
        }
        long mapId = guard.mapOfSnapshot(snapshotId);
        guard.edit(mapId);
        RelMap m = lock(mapId);
        Snapshot s = snapshot(snapshotId, m);
        CharacterCard c = bytes == null ? s.findCard(name).orElse(null) : s.card(name);
        if (c == null) return 0;
        c.setPhotoMeta(bytes == null ? null : type);
        s.touch();
        em.flush();
        photos.write(c.getId(), bytes);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", c.getId());
        data.put("name", c.getName());
        data.put("photoVersion", c.getPhotoVersion());
        record(m, userId, username, null, bytes == null ? "photo.delete" : "photo.set", new Result(s.getId(), "card:" + c.getId(), data));
        return c.getPhotoVersion() == null ? 0 : c.getPhotoVersion();
    }

    /**
     * 운영자 강제 삭제용 (AdminService만 부른다): 권한 확인 없이 카드 사진을 지우고 photo.delete 연산으로 남겨
     * 열려 있는 멤버 화면에도 바로 반영한다. 사진이 없으면 아무것도 하지 않고 false.
     */
    public boolean removePhotoAsAdmin(long cardId, Long adminId, String adminName) {
        CharacterCard found = em.find(CharacterCard.class, cardId);
        if (found == null) throw new NotFoundException("인물 카드가 없어요: " + cardId);
        RelMap m = lock(found.getSnapshot().getMap().getId());
        CharacterCard c = em.find(CharacterCard.class, cardId);
        if (!c.hasPhoto()) return false;
        Snapshot s = c.getSnapshot();
        c.setPhotoMeta(null);
        s.touch();
        em.flush();
        photos.write(c.getId(), null);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", c.getId());
        data.put("name", c.getName());
        data.put("photoVersion", c.getPhotoVersion());
        record(m, adminId, adminName, null, "photo.delete", new Result(s.getId(), "card:" + c.getId(), data));
        em.flush(); // 같은 트랜잭션에서 다음 사진을 지울 때 lock()의 refresh가 올린 version을 되돌리지 않게
        return true;
    }

    /** after 다음 연산들. 너무 많으면 reload=true (화면이 전체를 다시 불러온다). */
    @Transactional(readOnly = true)
    public Replay since(Long mapId, long after) {
        RelMap m = maps.getOrThrow(mapId);
        List<MapOp> list = ops.findByMapIdAndSeqGreaterThanOrderBySeqAsc(mapId, after, Limit.of(REPLAY_MAX + 1));
        boolean gap = !list.isEmpty() && list.get(0).getSeq() != after + 1;
        if (list.size() > REPLAY_MAX || gap) return new Replay(m.getVersion(), true, List.of());
        return new Replay(m.getVersion(), false, list.stream().map(MapOp::getBody).toList());
    }

    public record Replay(long seq, boolean reload, List<String> ops) {
        /** {"t":"replay","seq","reload","ops":[...]} 연산은 저장한 JSON 그대로. */
        public String json() {
            return "{\"t\":\"replay\",\"seq\":" + seq + ",\"reload\":" + reload + ",\"ops\":[" + String.join(",", ops) + "]}";
        }
    }

    // ---- 적용 ----

    private record Result(Long snapshotId, String target, Object data) {}

    private Result run(RelMap m, String type, Op op) {
        return switch (type) {
            case "relation.add" -> addRelation(m, op);
            case "relation.update" -> updateRelation(m, op);
            case "relation.delete" -> deleteRelation(m, op);
            case "card.add" -> addCard(m, op);
            case "card.update" -> updateCard(m, op);
            case "card.delete" -> deleteCard(m, op);
            case "position.set" -> move(m, op);
            case "position.clear" -> clearPositions(m, op);
            case "affiliation.add" -> addAffiliation(m, op);
            case "affiliation.update" -> renameAffiliation(m, op);
            case "affiliation.delete" -> deleteAffiliation(m, op);
            case "snapshot.add" -> addSnapshot(m, op);
            case "snapshot.update" -> updateSnapshot(m, op);
            default -> throw new BadRequestException("모르는 연산이에요: " + type);
        };
    }

    private Result addRelation(RelMap m, Op op) {
        Snapshot s = snapshot(op.snapshotId(), m);
        String a = name(op.a()), b = name(op.b());
        if (a.equals(b)) throw new BadRequestException("같은 인물끼리는 관계를 만들 수 없어요: " + a);
        RelationLine r = s.addRelation();
        r.set(a, b, check(KIND, op.kind(), "one"), text(op.label(), "관계"), color(op.color()),
                Boolean.TRUE.equals(op.starred()), check(STATUS, op.status(), "open"));
        List<CardDto> added = ensureCards(s, a, b);
        s.touch();
        em.flush();
        return new Result(s.getId(), "relation:" + r.getId(), Map.of("relation", RelationDto.of(r), "cards", added));
    }

    /** 보낸 칸만 바꾼다. */
    private Result updateRelation(RelMap m, Op op) {
        RelationLine r = find(RelationLine.class, op.id(), "관계");
        Snapshot s = owned(r.getSnapshot(), m);
        checkRev(m, "relation:" + r.getId(), r.getRev(), op, () -> RelationDto.of(r));
        String a = op.a() == null ? r.getFromName() : name(op.a());
        String b = op.b() == null ? r.getToName() : name(op.b());
        if (a.equals(b)) throw new BadRequestException("같은 인물끼리는 관계를 만들 수 없어요: " + a);
        r.set(a, b,
                op.kind() == null ? r.getKind() : check(KIND, op.kind(), "one"),
                op.label() == null ? r.getLabel() : text(op.label(), "관계"),
                op.color() == null ? r.getColor() : color(op.color()),
                op.starred() == null ? r.isStarred() : op.starred(),
                op.status() == null ? r.getStatus() : check(STATUS, op.status(), "open"));
        r.bump();
        List<CardDto> added = ensureCards(s, a, b);
        s.touch();
        em.flush();
        return new Result(s.getId(), "relation:" + r.getId(), Map.of("relation", RelationDto.of(r), "cards", added));
    }

    private Result deleteRelation(RelMap m, Op op) {
        RelationLine r = find(RelationLine.class, op.id(), "관계");
        Snapshot s = owned(r.getSnapshot(), m);
        checkRev(m, "relation:" + r.getId(), r.getRev(), op, () -> RelationDto.of(r));
        Long id = r.getId();
        s.getRelations().remove(r);
        s.touch();
        return new Result(s.getId(), "relation:" + id, Map.of("id", id));
    }

    private Result addCard(RelMap m, Op op) {
        Snapshot s = snapshot(op.snapshotId(), m);
        CharacterCard c = s.card(name(op.name()));
        s.touch();
        em.flush();
        return new Result(s.getId(), "card:" + c.getId(), CardDto.of(c));
    }

    private Result updateCard(RelMap m, Op op) {
        CharacterCard c = find(CharacterCard.class, op.id(), "인물");
        Snapshot s = owned(c.getSnapshot(), m);
        checkRev(m, "card:" + c.getId(), c.getRev(), op, () -> CardDto.of(c));
        if (op.description() != null) c.setDescription(limit(op.description(), 2000, "설명"));
        if (op.badges() != null) c.setBadges(limit(op.badges(), 255, "뱃지"));
        if (Boolean.TRUE.equals(op.clearMain())) c.setMainOverride(null);
        else if (op.main() != null) c.setMainOverride(op.main());
        if (op.affiliations() != null) {
            Set<Long> valid = new HashSet<>();
            for (Affiliation a : m.getAffiliations()) valid.add(a.getId());
            c.setAffiliationIds(op.affiliations().stream().filter(valid::contains).distinct().toList());
        }
        c.bump();
        s.touch();
        return new Result(s.getId(), "card:" + c.getId(), CardDto.of(c));
    }

    /** 인물을 지우면 그 인물이 나오는 관계도 함께 지운다. */
    private Result deleteCard(RelMap m, Op op) {
        CharacterCard c = find(CharacterCard.class, op.id(), "인물");
        Snapshot s = owned(c.getSnapshot(), m);
        checkRev(m, "card:" + c.getId(), c.getRev(), op, () -> CardDto.of(c));
        String name = c.getName();
        List<Long> gone = new ArrayList<>();
        s.getRelations().removeIf(r -> {
            boolean hit = r.getFromName().equals(name) || r.getToName().equals(name);
            if (hit) gone.add(r.getId());
            return hit;
        });
        Long id = c.getId();
        s.getCards().remove(c);
        s.touch();
        return new Result(s.getId(), "card:" + id, Map.of("id", id, "name", name, "relations", gone));
    }

    /** 위치는 겹쳐도 묻지 않는다. 마지막으로 받은 위치가 최종. */
    private Result move(RelMap m, Op op) {
        CharacterCard c = find(CharacterCard.class, op.id(), "인물");
        Snapshot s = owned(c.getSnapshot(), m);
        if (op.x() == null || op.y() == null || !Double.isFinite(op.x()) || !Double.isFinite(op.y())) {
            throw new BadRequestException("위치가 올바르지 않아요.");
        }
        c.moveTo(op.x(), op.y());
        s.touch();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", c.getId());
        data.put("x", op.x());
        data.put("y", op.y());
        return new Result(s.getId(), "position:" + c.getId(), data);
    }

    private Result clearPositions(RelMap m, Op op) {
        Snapshot s = snapshot(op.snapshotId(), m);
        s.getCards().forEach(c -> c.moveTo(null, null));
        s.touch();
        return new Result(s.getId(), "positions:" + s.getId(), Map.of());
    }

    /** 같은 이름(앞뒤 공백 무시)이 이미 있으면 그걸 돌려준다. */
    private Result addAffiliation(RelMap m, Op op) {
        String n = text(op.name(), "소속 이름");
        Affiliation a = m.getAffiliations().stream().filter(x -> x.getName().equals(n)).findFirst()
                .orElseGet(() -> m.addAffiliation(n));
        m.touch();
        em.flush();
        return new Result(null, "affiliation:" + a.getId(), AffiliationDto.of(a));
    }

    private Result renameAffiliation(RelMap m, Op op) {
        Affiliation a = find(Affiliation.class, op.id(), "소속");
        if (!a.getMap().getId().equals(m.getId())) throw new NotFoundException("소속이 없어요: " + op.id());
        checkRev(m, "affiliation:" + a.getId(), a.getRev(), op, () -> AffiliationDto.of(a));
        String n = text(op.name(), "소속 이름");
        if (m.getAffiliations().stream().anyMatch(x -> x != a && x.getName().equals(n))) {
            throw new BadRequestException("이미 있는 소속 이름이에요: " + n);
        }
        a.setName(n);
        a.bump();
        m.touch();
        return new Result(null, "affiliation:" + a.getId(), AffiliationDto.of(a));
    }

    /** 지우면 이 관계도 모든 시점의 인물 카드에서도 빠진다. */
    private Result deleteAffiliation(RelMap m, Op op) {
        Affiliation a = find(Affiliation.class, op.id(), "소속");
        if (!a.getMap().getId().equals(m.getId())) throw new NotFoundException("소속이 없어요: " + op.id());
        checkRev(m, "affiliation:" + a.getId(), a.getRev(), op, () -> AffiliationDto.of(a));
        Long id = a.getId();
        m.removeAffiliation(a);
        m.touch();
        return new Result(null, "affiliation:" + id, Map.of("id", id));
    }

    /** 새 시점. copyFrom이 있으면 그 시점(관계, 위치, 색, 별표, 소속, 사진)을 복사한다. */
    private Result addSnapshot(RelMap m, Op op) {
        String n = text(op.name(), "시점 이름");
        Snapshot s;
        if (op.copyFrom() != null) s = m.copySnapshot(snapshot(op.copyFrom(), m), n);
        else s = m.addSnapshot(n, "");
        s.setEpisode(episode(op.episode()));
        s.touch();
        em.flush();
        if (op.copyFrom() != null) photos.copy(op.copyFrom(), s.getId());
        return new Result(s.getId(), "snapshot:" + s.getId(), SnapshotSummary.of(s));
    }

    /** 보낸 칸만. clearEpisode면 회차를 비우고, clearText면 예전 관계 글을 비운다. */
    private Result updateSnapshot(RelMap m, Op op) {
        Snapshot s = snapshot(op.id(), m);
        checkRev(m, "snapshot:" + s.getId(), s.getRev(), op, () -> SnapshotSummary.of(s));
        if (op.name() != null) s.setName(text(op.name(), "시점 이름"));
        if (Boolean.TRUE.equals(op.clearEpisode())) s.setEpisode(null);
        else if (op.episode() != null) s.setEpisode(episode(op.episode()));
        if (Boolean.TRUE.equals(op.clearText())) s.setRelationsText("");
        s.bump();
        s.touch();
        return new Result(s.getId(), "snapshot:" + s.getId(), SnapshotSummary.of(s));
    }

    // ---- 기록·알림 ----

    private String record(RelMap m, Long userId, String username, String cid, String type, Result r) {
        long seq = m.nextVersion();
        m.touch();
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("t", "op");
        event.put("seq", seq);
        event.put("type", type);
        event.put("by", username);
        event.put("clientOpId", cid);
        event.put("snapshotId", r.snapshotId());
        event.put("data", r.data());
        String body = json.writeValueAsString(event);
        if (body.length() > 8000) throw new BadRequestException("한 번에 너무 많이 바꿨어요.");
        ops.save(new MapOp(m.getId(), seq, userId, cid, type, r.target(), body));
        long mapId = m.getId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                hub.publish(mapId, body);
            }
        });
        return body;
    }

    /**
     * 내가 보던 rev와 서버 rev가 다르면 저장하지 않는다.
     * 응답: 409 CONFLICT "○○님이 방금 이 줄을 고쳤어요", mine(내가 보낸 것), theirs(서버 지금 값), by.
     */
    private void checkRev(RelMap m, String target, long current, Op op, java.util.function.Supplier<Object> theirs) {
        if (op.rev() == null) throw new BadRequestException("rev가 필요해요.");
        if (op.rev() == current) return;
        String by = ops.findFirstByMapIdAndTargetOrderBySeqDesc(m.getId(), target)
                .map(MapOp::getAccountId).flatMap(accounts::findById).map(a -> a.getUsername()).orElse("다른 멤버");
        throw new ApiError(HttpStatus.CONFLICT, "CONFLICT", by + "님이 방금 이 줄을 고쳤어요.")
                .with("by", by).with("mine", op).with("theirs", theirs.get());
    }

    // ---- 도우미 ----

    /**
     * 관계도 행을 잠그고(SELECT … FOR UPDATE) 그 순간의 값으로 다시 읽는다.
     * 권한 확인(guard)이 같은 트랜잭션에서 먼저 읽어 둔 객체를 그대로 쓰면 version이 낡아 seq가 겹친다.
     */
    private RelMap lock(Long mapId) {
        RelMap m = em.find(RelMap.class, mapId);
        if (m == null) throw new NotFoundException("관계도가 없어요: " + mapId);
        em.refresh(m, LockModeType.PESSIMISTIC_WRITE);
        return m;
    }

    private <T> T find(Class<T> type, Long id, String what) {
        T x = id == null ? null : em.find(type, id);
        if (x == null) throw new NotFoundException(what + "이(가) 없어요: " + id);
        return x;
    }

    private Snapshot snapshot(Long id, RelMap m) {
        return owned(find(Snapshot.class, id, "시점"), m);
    }

    /** 다른 관계도의 것을 이 관계도 연산으로 못 고치게 한다. */
    private static Snapshot owned(Snapshot s, RelMap m) {
        if (!Objects.equals(s.getMap().getId(), m.getId())) throw new NotFoundException("시점이 없어요: " + s.getId());
        return s;
    }

    private static List<CardDto> ensureCards(Snapshot s, String... names) {
        List<CardDto> added = new ArrayList<>();
        for (String n : names) {
            if (s.findCard(n).isEmpty()) added.add(CardDto.of(s.card(n)));
        }
        return added;
    }

    private static String name(String v) {
        return limit(text(v, "인물 이름"), 60, "인물 이름");
    }

    private static String text(String v, String what) {
        if (v == null || v.isBlank()) throw new BadRequestException(what + "을(를) 비울 수 없어요.");
        return limit(v.strip(), 255, what);
    }

    private static String limit(String v, int max, String what) {
        if (v.length() > max) throw new BadRequestException(what + "은(는) " + max + "자까지예요.");
        return v;
    }

    private static String check(Pattern p, String v, String fallback) {
        if (v == null) return fallback;
        if (!p.matcher(v).matches()) throw new BadRequestException("값이 올바르지 않아요: " + v);
        return v;
    }

    private static String color(String v) {
        if (v == null || v.isEmpty()) return null;
        return check(COLOR, v, null);
    }

    private static Integer episode(Integer v) {
        if (v != null && (v < 0 || v > 999_999)) throw new BadRequestException("회차는 0~999999예요.");
        return v;
    }
}
