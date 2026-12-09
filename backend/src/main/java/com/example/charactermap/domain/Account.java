package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 계정 하나. 관계도의 작성자·공동작업자가 된다. (정책 13장) */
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

    protected Account() {}

    public Account(String username, Role role) {
        this.username = username;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public Role getRole() { return role; }
    public boolean isAdmin() { return role == Role.ADMIN; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public enum Role { USER, ADMIN }
}
