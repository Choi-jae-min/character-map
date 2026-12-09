package com.example.charactermap.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 작품 하나 (공용 작품 정보). 같은 작품의 관계도(RelMap)가 여러 개 이 작품을 가리킨다.
 * 이름·장르는 운영자만 고친다 (정책 6장).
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

    protected Work() {}

    public Work(String title) { this.title = title; }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getGenre() { return genre; }
    /** 빈 글자는 "장르 없음"(null)으로 저장한다. */
    public void setGenre(String genre) { this.genre = genre == null || genre.isBlank() ? null : genre.strip(); }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
