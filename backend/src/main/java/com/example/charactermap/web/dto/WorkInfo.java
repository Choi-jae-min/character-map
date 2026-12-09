package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Work;

/** 공용 작품 정보 (정책 6장). */
public record WorkInfo(Long id, String title, String genre) {
    public static WorkInfo of(Work w) {
        return new WorkInfo(w.getId(), w.getTitle(), w.getGenre());
    }
}
