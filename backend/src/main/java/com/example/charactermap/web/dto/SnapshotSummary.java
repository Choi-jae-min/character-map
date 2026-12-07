package com.example.charactermap.web.dto;

import com.example.charactermap.domain.Snapshot;

public record SnapshotSummary(Long id, String name) {
    public static SnapshotSummary of(Snapshot s) {
        return new SnapshotSummary(s.getId(), s.getName());
    }
}
