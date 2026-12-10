package com.example.charactermap.web.dto;

import com.example.charactermap.domain.RelMap;

import java.util.List;

/**
 * 관계도와 그 안의 시점 목록, 소속 목록.
 * visibility: "private" · "public". version: 마지막 연산 번호.
 * role: 지금 보는 사람의 역할 "owner" · "editor" · "viewer" · "admin"(운영자, 읽기만) (정책 5장 권한 표).
 * hidden: 신고로 내린 사유 (내려가 있지 않으면 null). 멤버만 이 관계도를 볼 수 있을 때라 사유를 보여 준다 (9장 띠).
 */
public record MapDetail(Long id, Long workId, String title, String genre, String owner, String visibility, long version,
                        String role, String hidden, List<SnapshotSummary> snapshots, List<AffiliationDto> affiliations) {
    public static MapDetail of(RelMap m, String role) {
        return new MapDetail(m.getId(), m.getWork().getId(), m.getWork().getTitle(), m.getWork().getGenre(),
                m.getOwner().getUsername(), m.getVisibility().name().toLowerCase(), m.getVersion(), role,
                m.isHidden() ? m.getHiddenReason() : null,
                m.getSnapshots().stream().map(SnapshotSummary::of).toList(),
                m.getAffiliations().stream().map(AffiliationDto::of).toList());
    }
}
