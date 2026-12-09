package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 이메일 인증·비밀번호 재설정 토큰. 원문은 메일에만 있고 여기엔 해시만 둔다. 한 번만 쓴다. */
@Entity
public class AccountToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Kind kind;

    @Column(nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    private LocalDateTime usedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected AccountToken() {}

    public AccountToken(Account account, Kind kind, String tokenHash, LocalDateTime expiresAt) {
        this.account = account;
        this.kind = kind;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean usable(LocalDateTime now) { return usedAt == null && now.isBefore(expiresAt); }
    public void use() { usedAt = LocalDateTime.now(); }

    public Account getAccount() { return account; }
    public Kind getKind() { return kind; }
    public String getTokenHash() { return tokenHash; }
    public LocalDateTime getUsedAt() { return usedAt; }

    public enum Kind { VERIFY, RESET }
}
