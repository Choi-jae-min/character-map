package com.example.charactermap.web;

import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.service.ShareService;
import com.example.charactermap.web.dto.ShareDtos.InviteCard;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 받은 초대: 수락·거절. 작성자의 취소도 여기 (정책 5장). */
@RestController
@RequestMapping("/api/invites")
public class InviteController {
    private final ShareService share;

    public InviteController(ShareService share) {
        this.share = share;
    }

    /** 내가 받은 대기 중인 초대 */
    @GetMapping
    public List<InviteCard> received() {
        return share.received(CurrentUser.require().id());
    }

    /** 받은 사람만 본다. */
    @GetMapping("/{id}")
    public InviteCard get(@PathVariable Long id) {
        return share.get(id, CurrentUser.require().id());
    }

    /** 정원이 찼으면 409 FULL, 만료·취소됐으면 410. */
    @PostMapping("/{id}/accept")
    public InviteCard accept(@PathVariable Long id) {
        return share.accept(id, CurrentUser.require().id());
    }

    @PostMapping("/{id}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@PathVariable Long id) {
        share.decline(id, CurrentUser.require().id());
    }

    /** 작성자가 대기 중인 초대를 취소한다. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long id) {
        share.cancel(id);
    }
}
