package com.example.charactermap.service;

import com.example.charactermap.domain.*;
import com.example.charactermap.web.Dtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
@Transactional
public class MapService {
    private final WorkRepository works;
    private final SnapshotRepository snapshots;
    private final AffiliationRepository affiliations;

    public MapService(WorkRepository works, SnapshotRepository snapshots, AffiliationRepository affiliations) {
        this.works = works;
        this.snapshots = snapshots;
        this.affiliations = affiliations;
    }

    @Transactional(readOnly = true)
    public List<WorkSummary> listWorks() {
        return works.findAllByOrderByCreatedAtAsc().stream().map(WorkSummary::of).toList();
    }

    public WorkDetail createWork(String title, String firstSnapshotName) {
        Work w = new Work(title);
        w.addSnapshot(firstSnapshotName, "");
        return WorkDetail.of(works.save(w));
    }

    @Transactional(readOnly = true)
    public WorkDetail getWork(Long id) {
        return WorkDetail.of(work(id));
    }

    public WorkDetail renameWork(Long id, String title) {
        Work w = work(id);
        w.setTitle(title.strip());
        return WorkDetail.of(w);
    }

    // ---- 시점 ----

    /** 새 시점. copyFrom이 있으면 그 시점(관계, 위치, 색, 별표, 소속)을 복사한다. */
    public SnapshotSummary createSnapshot(Long workId, String name, Long copyFrom) {
        Work w = work(workId);
        Snapshot s;
        if (copyFrom != null) {
            Snapshot from = snapshot(copyFrom);
            if (!from.getWork().getId().equals(workId)) throw bad("다른 작품의 시점은 복사할 수 없어요.");
            s = w.copySnapshot(from, name.strip());
        } else {
            s = w.addSnapshot(name.strip(), "");
        }
        works.flush();
        return SnapshotSummary.of(s);
    }

    public SnapshotSummary renameSnapshot(Long id, String name) {
        Snapshot s = snapshot(id);
        s.setName(name.strip());
        return SnapshotSummary.of(s);
    }

    @Transactional(readOnly = true)
    public SnapshotDetail getSnapshot(Long id) {
        Snapshot s = snapshot(id);
        // 관계 이름마다 고른 색. 지금 시점의 색이 가장 우선이고, 그다음은 나중 시점 순.
        Map<String, String> labelColors = new LinkedHashMap<>();
        List<Snapshot> all = new ArrayList<>(s.getWork().getSnapshots());
        all.remove(s);
        all.add(s);
        for (Snapshot other : all) {
            for (RelationLine r : other.getRelations()) {
                if (r.getColor() != null) labelColors.put(r.getLabel(), r.getColor());
            }
        }
        return new SnapshotDetail(s.getId(), s.getWork().getId(), s.getName(), s.getRelationsText(),
                s.getRelations().stream().map(RelationDto::of).toList(),
                s.getCards().stream().map(CardDto::of).toList(),
                labelColors);
    }

    public void updateText(Long id, String text) {
        snapshot(id).setRelationsText(text == null ? "" : text);
    }

    // ---- 관계 ----

    /** 시점의 관계 목록을 통째로 바꾼다. 관계에 나온 인물은 카드가 없으면 만든다. */
    public void replaceRelations(Long id, List<RelationDto> list) {
        Snapshot s = snapshot(id);
        s.clearRelations();
        snapshots.flush();
        for (RelationDto d : list) {
            String a = d.a().strip(), b = d.b().strip();
            if (a.equals(b)) throw bad("같은 인물끼리는 관계를 만들 수 없어요: " + a);
            s.addRelation().set(a, b, d.kind() == null ? "one" : d.kind(), d.label().strip(), d.color(), d.starred(),
                    d.status() == null ? "open" : d.status());
            s.card(a);
            s.card(b);
        }
    }

    // ---- 인물 카드 ----

    public CardDto updateCard(Long id, UpdateCard body) {
        Snapshot s = snapshot(id);
        CharacterCard c = s.card(body.name().strip());
        c.setDescription(body.description());
        c.setBadges(body.badges());
        c.setMainOverride(body.main());
        if (body.affiliations() != null) {
            Set<Long> valid = new HashSet<>();
            for (Affiliation a : s.getWork().getAffiliations()) valid.add(a.getId());
            List<Long> ids = body.affiliations().stream().filter(valid::contains).distinct().toList();
            c.setAffiliationIds(ids);
        }
        return CardDto.of(c);
    }

    /** 인물을 지우면 그 인물이 나오는 관계도 함께 지운다. */
    public void deleteCard(Long id, String name) {
        Snapshot s = snapshot(id);
        s.getRelations().removeIf(r -> r.getFromName().equals(name) || r.getToName().equals(name));
        s.getCards().removeIf(c -> c.getName().equals(name));
    }

    public void savePositions(Long id, List<Position> positions) {
        Snapshot s = snapshot(id);
        for (Position p : positions) {
            s.card(p.name()).moveTo(p.x(), p.y());
        }
    }

    public void clearPositions(Long id) {
        snapshot(id).getCards().forEach(c -> c.moveTo(null, null));
    }

    public int savePhoto(Long id, String name, byte[] bytes, String type) {
        if (bytes == null || bytes.length == 0) throw bad("이미지가 비어 있어요.");
        if (bytes.length > 2_000_000) throw bad("이미지가 너무 커요 (2MB까지).");
        if (type == null || !type.startsWith("image/")) throw bad("이미지 파일만 올릴 수 있어요.");
        CharacterCard c = snapshot(id).card(name);
        c.setPhoto(bytes, type);
        return c.getPhotoVersion();
    }

    public void deletePhoto(Long id, String name) {
        snapshot(id).findCard(name).ifPresent(c -> c.setPhoto(null, null));
    }

    @Transactional(readOnly = true)
    public Optional<Photo> photo(Long id, String name) {
        return snapshot(id).findCard(name).filter(c -> c.getPhoto() != null)
                .map(c -> new Photo(c.getPhoto(), c.getPhotoType()));
    }

    public record Photo(byte[] bytes, String type) {}

    // ---- 소속 ----

    /** 같은 이름(앞뒤 공백 무시)이 이미 있으면 새로 만들지 않고 그걸 돌려준다. */
    public AffiliationDto addAffiliation(Long workId, String name) {
        Work w = work(workId);
        String n = name.strip();
        Affiliation a = w.getAffiliations().stream().filter(x -> x.getName().equals(n)).findFirst()
                .orElseGet(() -> w.addAffiliation(n));
        works.flush();
        return AffiliationDto.of(a);
    }

    public AffiliationDto renameAffiliation(Long id, String name) {
        Affiliation a = affiliation(id);
        String n = name.strip();
        boolean taken = a.getWork().getAffiliations().stream().anyMatch(x -> x != a && x.getName().equals(n));
        if (taken) throw bad("이미 있는 소속 이름이에요: " + n);
        a.setName(n);
        return AffiliationDto.of(a);
    }

    public void deleteAffiliation(Long id) {
        Affiliation a = affiliation(id);
        a.getWork().removeAffiliation(a);
    }

    private Work work(Long id) {
        return works.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "작품이 없어요: " + id));
    }

    private Snapshot snapshot(Long id) {
        return snapshots.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "시점이 없어요: " + id));
    }

    private Affiliation affiliation(Long id) {
        return affiliations.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "소속이 없어요: " + id));
    }

    private static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }
}
