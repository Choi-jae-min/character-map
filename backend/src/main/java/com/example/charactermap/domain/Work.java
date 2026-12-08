package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 작품 하나. 작품 안에 여러 시점(Snapshot)과 소속 목록(Affiliation)이 있다. */
@Entity
public class Work {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    /** 장르 (선택). 비어 있으면 작품 둘러보기에서 "기타"로 묶는다. */
    @Column(length = 40)
    private String genre;

    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "work", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<Snapshot> snapshots = new ArrayList<>();

    @OneToMany(mappedBy = "work", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Affiliation> affiliations = new ArrayList<>();

    protected Work() {}

    public Work(String title) { this.title = title; }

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

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getGenre() { return genre; }
    /** 빈 글자는 "장르 없음"(null)으로 저장한다. */
    public void setGenre(String genre) { this.genre = genre == null || genre.isBlank() ? null : genre.strip(); }
    /** 가장 나중 시점 (시점 목록의 마지막). */
    public Snapshot latestSnapshot() { return snapshots.isEmpty() ? null : snapshots.get(snapshots.size() - 1); }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<Snapshot> getSnapshots() { return snapshots; }
    public List<Affiliation> getAffiliations() { return affiliations; }
}
