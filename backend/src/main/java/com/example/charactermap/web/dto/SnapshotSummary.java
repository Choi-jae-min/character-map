package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Snapshot;

/** 시점 이름과 몇 화까지(없으면 null). rev는 고친 번호. */
public record SnapshotSummary(Long id, long rev, String name, Integer episode) {
    public static SnapshotSummary of(Snapshot s) {
        return new SnapshotSummary(s.getId(), s.getRev(), s.getName(), s.getEpisode());
    }
}
