package com.example.charactermap.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/**
 * 운영자 강제 삭제 기록 한 줄 (정책 16장, 2026-12-10 결정). 덧붙이기만 한다.
 * 누가(번호와 아이디), 무엇을(가리키는 번호), 왜(분류와 사유), 언제. 지운 내용(사진·이름)은 남기지 않는다.
 * 외래 키가 없어서 지운 관계도·작품·운영자 계정이 사라져도 기록은 남는다. DB 트리거가 고치기·지우기를 막는다 (V6).
 */
@Entity
@Immutable
public class AdminRemoval {
    public enum Target { MAP, PHOTO, WORK }

    /** 강제 삭제는 이 셋 중 하나일 때만 한다. */
    public enum Category { PHOTO, NAME, COPYRIGHT }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long actorId;

    @Column(nullable = false, updatable = false, length = 20)
    private String actorUsername;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private Target target;

    @Column(updatable = false)
    private Long workId;

    @Column(updatable = false)
    private Long mapId;

    @Column(updatable = false)
    private Long snapshotId;

    @Column(updatable = false)
    private Long cardId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private Category category;

    @Column(nullable = false, updatable = false, length = 500)
    private String reason;

    /** 실제로 지운 범위 (V7). 예: "사진 1장: 카드 12 (시점 3)". 내용은 넣지 않는다. */
    @Column(updatable = false, length = 500)
    private String scope;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected AdminRemoval() {}

    public AdminRemoval(Long actorId, String actorUsername, Target target, Long workId, Long mapId, Long snapshotId,
                        Long cardId, Category category, String reason, String scope) {
        this.actorId = actorId;
        this.actorUsername = actorUsername;
        this.target = target;
        this.workId = workId;
        this.mapId = mapId;
        this.snapshotId = snapshotId;
        this.cardId = cardId;
        this.category = category;
        this.reason = reason;
        this.scope = scope;
    }

    public Long getId() { return id; }
    public Long getActorId() { return actorId; }
    public String getActorUsername() { return actorUsername; }
    public Target getTarget() { return target; }
    public Long getWorkId() { return workId; }
    public Long getMapId() { return mapId; }
    public Long getSnapshotId() { return snapshotId; }
    public Long getCardId() { return cardId; }
    public Category getCategory() { return category; }
    public String getReason() { return reason; }
    public String getScope() { return scope; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
