package com.example.charactermap.web.dto;

import com.example.charactermap.domain.RelMap;

import java.util.List;

/**
 * 관계도와 그 안의 시점 목록, 소속 목록.
 * visibility: "private" · "public". version: 마지막 연산 번호.
 * role: 지금 보는 사람의 역할 "owner" · "editor" · "viewer" (정책 5장 권한 표).
 */
public record MapDetail(Long id, Long workId, String title, String genre, String owner, String visibility, long version,
                        String role, List<SnapshotSummary> snapshots, List<AffiliationDto> affiliations) {
    public static MapDetail of(RelMap m, String role) {
        return new MapDetail(m.getId(), m.getWork().getId(), m.getWork().getTitle(), m.getWork().getGenre(),
                m.getOwner().getUsername(), m.getVisibility().name().toLowerCase(), m.getVersion(), role,
                m.getSnapshots().stream().map(SnapshotSummary::of).toList(),
                m.getAffiliations().stream().map(AffiliationDto::of).toList());
    }
}
