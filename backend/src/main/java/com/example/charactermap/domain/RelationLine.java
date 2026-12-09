package com.example.charactermap.domain;

import jakarta.persistence.*;

/**
 * 한 시점의 관계 한 줄 (예: 카엘 → 이서하 : 짝사랑).
 * 색, 주요 관계(별표), 상태(공개/비밀/끝남)는 시점마다 따로 저장한다.
 */
@Entity
@Table(name = "relation_line")
public class RelationLine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Snapshot snapshot;

    private int sortOrder;

    /** 고친 번호. 고칠 때마다 1씩 오른다 (같은 줄 겹침 확인, 정책 5장). */
    @Column(nullable = false)
    private long rev = 1;

    @Column(nullable = false)
    private String fromName;

    @Column(nullable = false)
    private String toName;

    /** one(→) · both(↔) · none(-) */
    @Column(nullable = false)
    private String kind = "one";

    @Column(nullable = false)
    private String label;

    /** 색 이름(슬롯: blue, orange …) 또는 직접 고른 색 "#rrggbb". */
    private String color;

    /** 주요 관계(별표). 별표가 있는 관계만 색으로 그린다. */
    private boolean starred;

    /** open(모두 아는 관계) · secret(숨긴 관계) · ended(끝난 관계) */
    @Column(nullable = false)
    private String status = "open";

    protected RelationLine() {}

    RelationLine(Snapshot snapshot, int sortOrder) {
        this.snapshot = snapshot;
        this.sortOrder = sortOrder;
    }

    void copyFrom(RelationLine o) {
        set(o.fromName, o.toName, o.kind, o.label, o.color, o.starred, o.status);
    }

    public void set(String fromName, String toName, String kind, String label, String color, boolean starred, String status) {
        this.fromName = fromName;
        this.toName = toName;
        this.kind = kind;
        this.label = label;
        this.color = color;
        this.starred = starred;
        this.status = status;
    }

    public Long getId() { return id; }
    public long getRev() { return rev; }
    public Snapshot getSnapshot() { return snapshot; }
    public void bump() { rev++; }
    public int getSortOrder() { return sortOrder; }
    public String getFromName() { return fromName; }
    public String getToName() { return toName; }
    public String getKind() { return kind; }
    public String getLabel() { return label; }
    public String getColor() { return color; }
    public boolean isStarred() { return starred; }
    public String getStatus() { return status; }
}
