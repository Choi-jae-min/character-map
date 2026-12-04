package com.example.charactermap.domain;

import jakarta.persistence.*;

/** 한 시점에서 인물 한 명의 카드: 관계도 위 위치, 설명, 뱃지. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"snapshot_id", "name"}))
public class CharacterCard {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Snapshot snapshot;

    @Column(nullable = false)
    private String name;

    /** 사용자가 끌어다 놓은 위치. 비어 있으면 자동 배치. */
    private Double x;
    private Double y;

    private String description;

    /** 쉼표로 구분한 뱃지 목록 (예: "주인공,사망"). 2단계에서 사용. */
    private String badges;

    protected CharacterCard() {}

    CharacterCard(Snapshot snapshot, String name) {
        this.snapshot = snapshot;
        this.name = name;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public Double getX() { return x; }
    public Double getY() { return y; }
    public void moveTo(Double x, Double y) { this.x = x; this.y = y; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getBadges() { return badges; }
    public void setBadges(String badges) { this.badges = badges; }
}
