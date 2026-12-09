package com.example.charactermap.web.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 공동 편집·공개 범위 요청·응답 모양 (정책 5장). */
public final class ShareDtos {
    private ShareDtos() {}

    public record InviteForm(String email) {}

    public record VisibilityForm(String visibility) {}

    /** 관계도 멤버: 작성자, 공동작업자, (작성자에게만) 대기 중인 초대. max는 작성자 포함 정원. */
    public record Members(Person owner, List<Person> editors, List<Pending> invites, int max) {}

    public record Person(Long id, String username) {}

    public record Pending(Long id, String username, LocalDateTime expiresAt) {}

    /** 받은 초대 한 장 (홈 "받은 초대", /invites/{id} 화면). */
    public record InviteCard(Long id, Long mapId, String title, String owner, String status, LocalDateTime expiresAt) {}
}
