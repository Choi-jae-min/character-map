package com.example.charactermap.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.ArrayList;
import java.util.List;

/** 한 시점에서 인물 한 명의 카드: 위치, 설명, 뱃지, 소속, 주요 인물 표시, 사진. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"snapshot_id", "name"}))
public class CharacterCard {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 고친 번호. 고칠 때마다 1씩 오른다 (같은 줄 겹침 확인, 정책 5장). */
    @Column(nullable = false)
    private long rev = 1;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Snapshot snapshot;

    @Column(nullable = false)
    private String name;

    /** 사용자가 끌어다 놓은 위치. 비어 있으면 자동 배치. */
    private Double x;
    private Double y;

    @Column(length = 2000)
    private String description;

    /** 쉼표로 구분한 뱃지 목록 (예: "주인공,사망"). */
    private String badges;

    /** 주요 인물 직접 표시. null이면 관계 수로 자동, true/false면 사용자가 정한 값. */
    private Boolean mainOverride;

    /** 소속 (작품의 Affiliation id). 순서가 있고, 첫 번째가 카드에 보인다. */
    @ElementCollection
    @CollectionTable(name = "card_affiliation", joinColumns = @JoinColumn(name = "card_id"))
    @OrderColumn(name = "position")
    @Column(name = "affiliation_id")
    private List<Long> affiliationIds = new ArrayList<>();

    /** 사용자가 올린 썸네일 (화면에서 줄여서 올린 JPEG). */
    // H2에선 큰 varbinary, Postgres에선 bytea로 만들어진다.
    @JdbcTypeCode(SqlTypes.LONG32VARBINARY)
    @Basic(fetch = FetchType.LAZY)
    private byte[] photo;
    private String photoType;
    private Integer photoVersion;

    protected CharacterCard() {}

    CharacterCard(Snapshot snapshot, String name) {
        this.snapshot = snapshot;
        this.name = name;
    }

    void copyFrom(CharacterCard o) {
        x = o.x;
        y = o.y;
        description = o.description;
        badges = o.badges;
        mainOverride = o.mainOverride;
        affiliationIds = new ArrayList<>(o.affiliationIds);
        photo = o.photo;
        photoType = o.photoType;
        photoVersion = o.photoVersion;
    }

    public Long getId() { return id; }
    public long getRev() { return rev; }
    public Snapshot getSnapshot() { return snapshot; }
    public void bump() { rev++; }
    public String getName() { return name; }
    public Double getX() { return x; }
    public Double getY() { return y; }
    public void moveTo(Double x, Double y) { this.x = x; this.y = y; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getBadges() { return badges; }
    public void setBadges(String badges) { this.badges = badges; }
    public Boolean getMainOverride() { return mainOverride; }
    public void setMainOverride(Boolean mainOverride) { this.mainOverride = mainOverride; }
    public List<Long> getAffiliationIds() { return affiliationIds; }
    public void setAffiliationIds(List<Long> ids) { affiliationIds.clear(); affiliationIds.addAll(ids); }
    public byte[] getPhoto() { return photo; }
    public String getPhotoType() { return photoType; }
    public Integer getPhotoVersion() { return photo == null ? null : photoVersion; }
    public void setPhoto(byte[] photo, String type) {
        this.photo = photo;
        this.photoType = type;
        this.photoVersion = (photoVersion == null ? 0 : photoVersion) + 1;
    }
}
