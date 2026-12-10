package com.example.charactermap.web;

import com.example.charactermap.domain.AdminLog;
import com.example.charactermap.domain.AdminRemoval;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.service.AdminService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 운영자만 (/api/admin/**는 SecurityConfig가 ADMIN만 들여보낸다). 정책 16장, 2026-12-10 결정.
 * 운영자는 내용을 고치지 않는다: 공개 범위 바꾸기·신고로 내림·작품 정보 고치기 API는 없다.
 * 쓰기는 아래 강제 삭제 세 가지뿐이고, 모두 사유 분류(photo·name·copyright)와 사유 글이 필요하다.
 * 삭제 기록(admin_removal)은 읽기만 있다. 쓰거나 고치는 API는 없다.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    /** 본문: {"category": "photo" | "name" | "copyright", "reason": "…"} */
    public record Removal(String category, String reason) {}

    @DeleteMapping("/maps/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMap(@PathVariable Long id, @RequestBody(required = false) Removal body) {
        Removal b = body == null ? new Removal(null, null) : body;
        admin.removeMap(id, b.category(), b.reason(), CurrentUser.require());
    }

    /** 그 카드의 사진 하나만 (다른 시점의 같은 이름 카드로 넓히지 않음). 사유는 photo·copyright만. 지운 카드 번호를 돌려준다. */
    @DeleteMapping("/cards/{id}/photo")
    public Map<String, Object> removePhoto(@PathVariable Long id, @RequestBody(required = false) Removal body) {
        Removal b = body == null ? new Removal(null, null) : body;
        List<Long> ids = admin.removePhoto(id, b.category(), b.reason(), CurrentUser.require());
        return Map.of("removed", ids.size(), "cardIds", ids);
    }

    /** 작품 (관계도가 남아 있으면 409). 사유는 name·copyright만. */
    @DeleteMapping("/works/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeWork(@PathVariable Long id, @RequestBody(required = false) Removal body) {
        Removal b = body == null ? new Removal(null, null) : body;
        admin.removeWork(id, b.category(), b.reason(), CurrentUser.require());
    }

    /** 강제 삭제 기록 (최근 것부터, mapId로 좁히기). */
    @GetMapping("/removals")
    public List<RemovalEntry> removals(@RequestParam(required = false) Long mapId) {
        return admin.removals(mapId).stream().map(RemovalEntry::of).toList();
    }

    /** 예전(2026-12-10 전) 신고로 내림·풀어 줌 기록. 읽기만. */
    @GetMapping("/maps/{id}/log")
    public List<Entry> log(@PathVariable Long id) {
        return admin.log(id).stream().map(Entry::of).toList();
    }

    public record RemovalEntry(Long id, Long actorId, String actor, String target, Long workId, Long mapId, Long snapshotId,
                               Long cardId, String category, String reason, String scope, LocalDateTime at) {
        static RemovalEntry of(AdminRemoval r) {
            return new RemovalEntry(r.getId(), r.getActorId(), r.getActorUsername(), r.getTarget().name().toLowerCase(),
                    r.getWorkId(), r.getMapId(), r.getSnapshotId(), r.getCardId(), r.getCategory().name().toLowerCase(),
                    r.getReason(), r.getScope(), r.getCreatedAt());
        }
    }

    public record Entry(Long adminId, String action, String reason, LocalDateTime at) {
        static Entry of(AdminLog l) {
            return new Entry(l.getAdminId(), l.getAction().name().toLowerCase(), l.getReason(), l.getCreatedAt());
        }
    }
}
