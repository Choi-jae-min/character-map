package com.example.charactermap.web;

import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.MapService;
import com.example.charactermap.service.ShareService;
import com.example.charactermap.web.dto.MapBrief;
import com.example.charactermap.web.dto.MapDetail;
import com.example.charactermap.web.dto.Requests.CreateMap;
import com.example.charactermap.web.dto.ShareDtos.InviteForm;
import com.example.charactermap.web.dto.ShareDtos.Members;
import com.example.charactermap.web.dto.ShareDtos.Pending;
import com.example.charactermap.web.dto.ShareDtos.VisibilityForm;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 관계도 (작품 하나에 여러 개)와 공동 편집·공개 범위 (정책 5장) */
@RestController
@RequestMapping("/api/maps")
public class MapController {
    private final MapService maps;
    private final ShareService share;
    private final AccessGuard guard;

    public MapController(MapService maps, ShareService share, AccessGuard guard) {
        this.maps = maps;
        this.share = share;
        this.guard = guard;
    }

    /** 새 관계도. 만든 사람이 작성자이고 비공개로 시작한다. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MapDetail create(@Valid @RequestBody CreateMap body) {
        AccessGuard.requireNotAdmin();
        return maps.create(body.workId(), CurrentUser.require().id(), MapService.FIRST_SNAPSHOT);
    }

    /** 멤버이거나 전체 공개일 때만. 아니면 404. */
    @GetMapping("/{id}")
    public MapDetail get(@PathVariable Long id) {
        return maps.get(id, guard.read(id));
    }

    /** 공개 열람 확인 창용: 작품 이름과 시점 이름·회차만 (정책 8장). */
    @GetMapping("/{id}/brief")
    public MapBrief brief(@PathVariable Long id) {
        return maps.brief(id, guard.read(id));
    }

    /** 공개 범위 바꾸기 (작성자만). */
    @PatchMapping("/{id}")
    public MapDetail update(@PathVariable Long id, @RequestBody VisibilityForm body) {
        share.visibility(id, body.visibility());
        return maps.get(id, guard.read(id));
    }

    /** 관계도 지우기 (작성자만). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        share.delete(id);
    }

    @GetMapping("/{id}/members")
    public Members members(@PathVariable Long id) {
        return share.members(id, CurrentUser.require().id());
    }

    /** 작성자가 내보내기, 또는 공동작업자 본인이 나가기. */
    @DeleteMapping("/{id}/members/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable Long id, @PathVariable Long accountId) {
        share.remove(id, accountId, CurrentUser.require().id());
    }

    @PostMapping("/{id}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public Pending invite(@PathVariable Long id, @RequestBody InviteForm body) {
        return share.invite(id, body.email(), CurrentUser.require().id());
    }
}
