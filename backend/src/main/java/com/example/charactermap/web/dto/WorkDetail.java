package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Work;

import java.util.List;

/** 작품과 그 안의 시점 목록, 소속 목록. */
public record WorkDetail(Long id, String title, String genre, List<SnapshotSummary> snapshots, List<AffiliationDto> affiliations) {
    public static WorkDetail of(Work w) {
        return new WorkDetail(w.getId(), w.getTitle(), w.getGenre(),
                w.getSnapshots().stream().map(SnapshotSummary::of).toList(),
                w.getAffiliations().stream().map(AffiliationDto::of).toList());
    }
}
