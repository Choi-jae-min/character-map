package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 공동 편집 초대 (정책 5장). 작성자가 인증된 회원을 이메일로 지정하고, 받은 사람이 수락하면 참여한다.
 * 대기 중인 초대는 7일 뒤 만료되고 작성자가 그 전에 취소할 수 있다.
 */
@Entity
public class Invite {
    public static final Duration TTL = Duration.ofDays(7);

    public enum Status { PENDING, ACCEPTED, DECLINED, CANCELED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private RelMap map;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account invitee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.PENDING;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime expiresAt = createdAt.plus(TTL);

    private LocalDateTime decidedAt;

    protected Invite() {}

    public Invite(RelMap map, Account invitee) {
        this.map = map;
        this.invitee = invitee;
    }

    /** 아직 답하지 않았고 만료되지 않았다. */
    public boolean waiting(LocalDateTime now) {
        return status == Status.PENDING && now.isBefore(expiresAt);
    }

    public void close(Status to) {
        status = to;
        decidedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public RelMap getMap() { return map; }
    public Account getInvitee() { return invitee; }
    public Status getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
}
