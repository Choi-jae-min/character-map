package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 관계도 하나. 작품(Work) 하나에 관계도가 여러 개 있을 수 있다 (정책 6장).
 * 관계도 안에 여러 시점(Snapshot)과 소속 목록(Affiliation)이 있다.
 * version: 관계도가 바뀔 때마다 1씩 오르는 번호 (실시간 편집 순서, 정책 5장).
 */
@Entity
@Table(name = "map")
public class RelMap {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Work work;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Visibility visibility = Visibility.PRIVATE;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(nullable = false)
    private long version;

    /** 신고로 내린 때와 사유 (정책 9·16장). 내려가 있으면 공개로 바꿔도 비공개처럼 동작한다. */
    private LocalDateTime hiddenAt;

    @Column(length = 500)
    private String hiddenReason;

    @OneToMany(mappedBy = "map", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<Snapshot> snapshots = new ArrayList<>();

    @OneToMany(mappedBy = "map", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Affiliation> affiliations = new ArrayList<>();

    protected RelMap() {}

    public RelMap(Work work, Account owner) {
        this.work = work;
        this.owner = owner;
    }

    public Snapshot addSnapshot(String name, String relationsText) {
        int order = snapshots.stream().mapToInt(Snapshot::getSortOrder).max().orElse(-1) + 1;
        Snapshot s = new Snapshot(this, name, order, relationsText);
        snapshots.add(s);
        return s;
    }

    /** 새 시점을 만들고 from 시점의 내용을 복사한다. */
    public Snapshot copySnapshot(Snapshot from, String name) {
        Snapshot s = addSnapshot(name, "");
        s.copyFrom(from);
        return s;
    }

    public Affiliation addAffiliation(String name) {
        Affiliation a = new Affiliation(this, name);
        affiliations.add(a);
        return a;
    }

    public void removeAffiliation(Affiliation a) {
        affiliations.remove(a);
        for (Snapshot s : snapshots) {
            for (CharacterCard c : s.getCards()) c.getAffiliationIds().remove(a.getId());
        }
    }

    /** 멤버가 아닌 사람도 볼 수 있는지: 전체 공개이고 신고로 내려가 있지 않을 때. */
    public boolean isOpen() { return visibility == Visibility.PUBLIC && hiddenAt == null; }

    public boolean isHidden() { return hiddenAt != null; }

    /** 운영자가 신고로 내린다. 내용은 그대로 둔다. */
    public void hide(String reason) {
        hiddenAt = LocalDateTime.now();
        hiddenReason = reason;
    }

    /** 운영자가 풀어 준다. 공개 범위는 비공개로 돌아가고, 작성자가 다시 공개로 바꾼다 (정책 16장). */
    public void unhide() {
        hiddenAt = null;
        hiddenReason = null;
        visibility = Visibility.PRIVATE;
    }

    /** 내용이 바뀔 때 부른다. */
    public void touch() { updatedAt = LocalDateTime.now(); }

    /** 다음 연산 번호로 올리고 그 번호를 돌려준다. */
    public long nextVersion() { return ++version; }

    /** 가장 나중 시점 (시점 목록의 마지막). */
    public Snapshot latestSnapshot() { return snapshots.isEmpty() ? null : snapshots.get(snapshots.size() - 1); }

    public Long getId() { return id; }
    public Work getWork() { return work; }
    public Account getOwner() { return owner; }
    public Visibility getVisibility() { return visibility; }
    public void setVisibility(Visibility visibility) { this.visibility = visibility; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public LocalDateTime getHiddenAt() { return hiddenAt; }
    public String getHiddenReason() { return hiddenReason; }
    public List<Snapshot> getSnapshots() { return snapshots; }
    public List<Affiliation> getAffiliations() { return affiliations; }
}
