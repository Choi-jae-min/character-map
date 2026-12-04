package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 작품 하나. 작품 안에 여러 시점(Snapshot)이 있다. */
@Entity
public class Work {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "work", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<Snapshot> snapshots = new ArrayList<>();

    protected Work() {}

    public Work(String title) { this.title = title; }

    public Snapshot addSnapshot(String name, String relationsText) {
        Snapshot s = new Snapshot(this, name, snapshots.size(), relationsText);
        snapshots.add(s);
        return s;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<Snapshot> getSnapshots() { return snapshots; }
}
