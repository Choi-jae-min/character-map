package com.example.charactermap.web.dto;

import java.util.List;

/**
 * 작품 페이지 (정책 6·8장): 작품 정보와 전체 공개 관계도 목록.
 * 관계도마다 시점 이름과 회차만 보여 준다. 인물 이름·관계는 넣지 않는다 (스포일러).
 * episode: 그 관계도에서 가장 큰 회차 (회차 순 정렬, 없으면 null → "회차 미표시").
 * canEdit: 지금 보는 사람이 작품 정보를 고칠 수 있는지 (주인·공동작업자, 운영자는 false).
 */
public record WorkPage(WorkInfo work, List<OpenMap> maps, boolean canEdit) {
    public record OpenMap(Long mapId, Integer episode, List<SnapshotSummary> snapshots) {}
}
