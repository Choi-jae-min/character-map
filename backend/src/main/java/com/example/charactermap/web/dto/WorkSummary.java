package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Work;

public record WorkSummary(Long id, String title) {
    public static WorkSummary of(Work w) {
        return new WorkSummary(w.getId(), w.getTitle());
    }
}
