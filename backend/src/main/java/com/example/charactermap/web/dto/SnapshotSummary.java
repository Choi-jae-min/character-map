package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Snapshot;

/** 시점 이름과 몇 화까지(없으면 null). */
public record SnapshotSummary(Long id, String name, Integer episode) {
    public static SnapshotSummary of(Snapshot s) {
        return new SnapshotSummary(s.getId(), s.getName(), s.getEpisode());
    }
}
