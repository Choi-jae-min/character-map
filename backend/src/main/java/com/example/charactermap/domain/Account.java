package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 계정 하나. 관계도의 작성자·공동작업자가 된다 (정책 13장). 비밀번호는 해시만 둔다. */
@Entity
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20, unique = true)
    private String username;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role = Role.USER;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(length = 100)
    private String passwordHash;

    /** 소문자로 저장한다. 운영자 계정은 환경 변수로 넣기 전까지 비어 있을 수 있다. */
    @Column(length = 254, unique = true)
    private String email;

    private LocalDateTime emailVerifiedAt;

    @Column(nullable = false)
    private boolean ageConfirmed;

    @Column(length = 40)
    private String termsVersion;

    private LocalDateTime termsAgreedAt;

    /** 비밀번호를 바꾸면 1 올린다. 세션의 값과 다르면 그 세션은 끊는다. */
    @Column(nullable = false)
    private int authVersion;

    protected Account() {}

    public Account(String username, Role role) {
        this.username = username;
        this.role = role;
    }

    /** 가입: 만 14세 이상 확인과 약관 동의 버전을 함께 남긴다. */
    public static Account signUp(String username, String email, String passwordHash, String termsVersion) {
        Account a = new Account(username, Role.USER);
        a.email = email;
        a.passwordHash = passwordHash;
        a.ageConfirmed = true;
        a.termsVersion = termsVersion;
        a.termsAgreedAt = LocalDateTime.now();
        return a;
    }

    public void verifyEmail() { if (emailVerifiedAt == null) emailVerifiedAt = LocalDateTime.now(); }

    /** 비밀번호를 바꾸고 다른 세션을 모두 끊는다. */
    public void changePassword(String hash) {
        passwordHash = hash;
        authVersion++;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public Role getRole() { return role; }
    public boolean isAdmin() { return role == Role.ADMIN; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getPasswordHash() { return passwordHash; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public boolean isVerified() { return emailVerifiedAt != null; }
    public boolean isAgeConfirmed() { return ageConfirmed; }
    public String getTermsVersion() { return termsVersion; }
    public int getAuthVersion() { return authVersion; }

    public enum Role { USER, ADMIN }
}
