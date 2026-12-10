package com.example.charactermap.service;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.AdminLog;
import com.example.charactermap.domain.AdminRemoval;
import com.example.charactermap.domain.AdminRemoval.Category;
import com.example.charactermap.domain.AdminRemoval.Target;
import com.example.charactermap.domain.CharacterCard;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.Work;
import com.example.charactermap.mail.Outbox;
import com.example.charactermap.repository.AdminLogRepository;
import com.example.charactermap.repository.AdminRemovalRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.security.Login;
import com.example.charactermap.share.AccessChanged;
import jakarta.persistence.EntityManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 운영자 처리 (정책 16장, 2026-12-10 결정).
 * 운영자는 모든 관계도를 볼 수 있지만 내용을 고치지 않는다. 쓸 수 있는 건 아래 강제 삭제뿐이다.
 * - 사유 분류: 부적절한 사진(PHOTO), 부적절한 이름(NAME), 저작권(COPYRIGHT). 사유 글은 꼭 적는다.
 * - 지우는 것과 같은 트랜잭션에서 admin_removal에 기록을 남긴다. 기록이 안 남으면 지우지도 않는다.
 */
@Service
@Transactional
public class AdminService {
    private static final Set<Category> PHOTO_CATEGORIES = Set.of(Category.PHOTO, Category.COPYRIGHT);
    private static final Set<Category> WORK_CATEGORIES = Set.of(Category.NAME, Category.COPYRIGHT);

    private final MapRepository maps;
    private final MemberRepository members;
    private final WorkRepository works;
    private final AdminLogRepository logs;
    private final AdminRemovalRepository removals;
    private final OpService ops;
    private final EntityManager em;
    private final Outbox outbox;
    private final ApplicationEventPublisher events;

    public AdminService(MapRepository maps, MemberRepository members, WorkRepository works, AdminLogRepository logs, AdminRemovalRepository removals,
                        OpService ops, EntityManager em, Outbox outbox, ApplicationEventPublisher events) {
        this.maps = maps;
        this.members = members;
        this.works = works;
        this.logs = logs;
        this.removals = removals;
        this.ops = ops;
        this.em = em;
        this.outbox = outbox;
        this.events = events;
    }

    /** 검사를 마친 사유. */
    public record Why(Category category, String reason) {}

    /** 분류와 사유 글을 검사한다. 분류는 photo · name · copyright 중 하나. */
    public static Why why(String category, String reason, Set<Category> allowed) {
        Category c;
        try {
            c = Category.valueOf(category == null ? "" : category.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("사유 분류는 photo(부적절한 사진), name(부적절한 이름), copyright(저작권) 중 하나예요.");
        }
        if (!allowed.contains(c)) {
            throw new BadRequestException("이 대상은 " + allowed.stream().map(x -> x.name().toLowerCase()).sorted().toList()
                    + " 사유로만 지울 수 있어요.");
        }
        if (reason == null || reason.isBlank()) throw new BadRequestException("지우는 사유를 적어 주세요.");
        String r = reason.strip();
        if (r.length() > 500) throw new BadRequestException("사유는 500자까지예요.");
        return new Why(c, r);
    }

    /** 관계도 통째로 지우기: 시점·인물·관계·사진·소속·멤버·초대·연산 기록이 같이 지워진다. 열린 연결은 4404로 끊긴다. */
    public void removeMap(long mapId, String category, String reason, Login admin) {
        Why w = why(category, reason, Set.of(Category.values()));
        RelMap m = maps.getOrThrow(mapId);
        List<CharacterCard> cards = m.getSnapshots().stream().flatMap(s -> s.getCards().stream()).toList();
        String scope = "관계도 " + m.getId() + " 전체: 시점 " + m.getSnapshots().size() + "개, 인물 카드 " + cards.size()
                + "장, 사진 " + cards.stream().filter(CharacterCard::hasPhoto).count() + "장, 공동작업자 "
                + members.countByMapId(m.getId()) + "명";
        removals.save(new AdminRemoval(admin.id(), admin.username(), Target.MAP, m.getWork().getId(), m.getId(), null, null,
                w.category(), w.reason(), scope));
        String to = m.getOwner().getEmail();
        String title = m.getWork().getTitle();
        maps.delete(m);
        events.publishEvent(AccessChanged.gone(mapId));
        if (to != null) {
            outbox.send(to, "운영 정책에 따라 관계도를 지웠어요",
                    "\"" + title + "\" 관계도를 운영 정책에 따라 지웠어요.\n\n분류: " + label(w.category()) + "\n사유: " + w.reason()
                            + "\n\n지운 관계도는 되살릴 수 없어요. 문의는 운영 연락처로 보내 주세요.");
        }
    }

    /**
     * 사진 지우기: 요청한 카드 번호의 사진 **하나만** 지운다 (2026-12-10 결정).
     * 같은 관계도의 다른 시점에 같은 이름 카드가 있어도 넓히지 않는다. 일괄 선택 기능은 없다.
     * 지운 카드 번호와 범위를 기록 한 줄로 남긴다. 내용(인물·관계·위치)은 그대로 둔다.
     * @return 실제로 사진을 지운 카드 번호
     */
    public List<Long> removePhoto(long cardId, String category, String reason, Login admin) {
        Why w = why(category, reason, PHOTO_CATEGORIES);
        CharacterCard c = em.find(CharacterCard.class, cardId);
        if (c == null) throw new NotFoundException("인물 카드가 없어요: " + cardId);
        Snapshot s = c.getSnapshot();
        RelMap m = s.getMap();
        if (!ops.removePhotoAsAdmin(c.getId(), admin.id(), admin.username())) {
            throw new NotFoundException("이 카드에는 지울 사진이 없어요: " + cardId);
        }
        removals.save(new AdminRemoval(admin.id(), admin.username(), Target.PHOTO, m.getWork().getId(), m.getId(),
                s.getId(), c.getId(), w.category(), w.reason(),
                "사진 1장: 카드 " + c.getId() + " (시점 " + s.getId() + "). 다른 시점의 카드는 그대로"));
        return List.of(c.getId());
    }

    /** 작품 지우기 (이름·저작권 문제). 그 작품을 가리키는 관계도가 남아 있으면 409: 관계도를 먼저 지운다. */
    public void removeWork(long workId, String category, String reason, Login admin) {
        Why w = why(category, reason, WORK_CATEGORIES);
        Work work = works.getOrThrow(workId);
        int left = maps.findByWorkIdOrderByUpdatedAtDesc(workId).size();
        if (left > 0) {
            throw ApiError.conflict("WORK_HAS_MAPS", "이 작품의 관계도 " + left + "개를 먼저 지워 주세요.").with("maps", left);
        }
        removals.save(new AdminRemoval(admin.id(), admin.username(), Target.WORK, workId, null, null, null,
                w.category(), w.reason(), "작품 " + workId + " 하나 (남은 관계도 0개)"));
        works.delete(work);
    }

    @Transactional(readOnly = true)
    public List<AdminRemoval> removals(Long mapId) {
        return mapId == null ? removals.findAllByOrderByIdDesc() : removals.findByMapIdOrderByIdAsc(mapId);
    }

    @Transactional(readOnly = true)
    public List<AdminLog> log(Long mapId) {
        return logs.findByMapIdOrderByCreatedAtAsc(mapId);
    }

    private static String label(Category c) {
        return switch (c) {
            case PHOTO -> "부적절한 사진";
            case NAME -> "부적절한 이름";
            case COPYRIGHT -> "저작권";
        };
    }
}
