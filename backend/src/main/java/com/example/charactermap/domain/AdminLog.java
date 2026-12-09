package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** 운영자 처리 기록: 누가, 언제, 어느 관계도에, 무엇을, 왜 (정책 16장). */
@Entity
public class AdminLog {
    public enum Action { HIDE, UNHIDE }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long adminId;

    @Column(nullable = false)
    private Long mapId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Action action;

    @Column(length = 500)
    private String reason;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected AdminLog() {}

    public AdminLog(Long adminId, Long mapId, Action action, String reason) {
        this.adminId = adminId;
        this.mapId = mapId;
        this.action = action;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Long getAdminId() { return adminId; }
    public Long getMapId() { return mapId; }
    public Action getAction() { return action; }
    public String getReason() { return reason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
