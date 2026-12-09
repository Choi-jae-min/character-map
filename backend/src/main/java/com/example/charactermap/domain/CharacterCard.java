package com.example.charactermap.domain;

import jakarta.persistence.*;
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

    /*
     * 사진 바이트(photo 칸, Postgres bytea)는 엔티티에 두지 않는다.
     * Hibernate 바이트코드 보강이 없어 @Basic(LAZY)가 듣지 않으므로, 엔티티에 두면 카드를 읽을 때마다
     * (시점 상세·홈·작품 목록·연산 적용…) 사진까지 DB에서 꺼낸다. 바이트는 CardPhotos(JDBC)로만 읽고 쓴다.
     * 여기에는 메타데이터만: photoType이 있으면 사진이 있다.
     */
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
    public boolean hasPhoto() { return photoType != null; }
    public String getPhotoType() { return photoType; }
    /** 사진이 없으면 null. 번호는 지워도 계속 올라가서 ETag가 겹치지 않는다. */
    public Integer getPhotoVersion() { return photoType == null ? null : photoVersion; }
    /** 사진 메타데이터만 바꾼다. 바이트는 CardPhotos.write로 같은 트랜잭션에서 쓴다. type이 null이면 지운 것. */
    public void setPhotoMeta(String type) {
        this.photoType = type;
        this.photoVersion = (photoVersion == null ? 0 : photoVersion) + 1;
    }
}
