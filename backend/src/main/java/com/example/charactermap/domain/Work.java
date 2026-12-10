package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 작품 하나. 만들 때마다 따로인 작품이고(같은 이름이어도), 만든 회원이 주인이다 (정책 6장, 2026-12-10 결정).
 * 이 작품을 가리키는 관계도는 모두 같은 주인의 것이다 (MapService가 남의 작품으로 관계도를 만들면 내 작품을 따로 만든다).
 * 이름·장르는 주인과 그 관계도들의 공동작업자만 고친다. 운영자는 고치지 않는다 (강제 삭제만).
 * owner가 없으면(V8 전 작품 중 관계도가 없던 것) 아무도 고치지 못한다.
 */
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

    /** 만든 회원 (V8). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private Account owner;

    protected Work() {}

    public Work(String title) { this.title = title; }

    public Work(String title, Account owner) {
        this.title = title;
        this.owner = owner;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getGenre() { return genre; }
    /** 빈 글자는 "장르 없음"(null)으로 저장한다. */
    public void setGenre(String genre) { this.genre = genre == null || genre.isBlank() ? null : genre.strip(); }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Account getOwner() { return owner; }
    public boolean ownedBy(Long accountId) { return owner != null && owner.getId().equals(accountId); }
}
