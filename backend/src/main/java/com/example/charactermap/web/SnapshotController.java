package com.example.charactermap.web;

import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.SnapshotService;
import com.example.charactermap.web.dto.SnapshotDetail;
import org.springframework.web.bind.annotation.*;

/** 시점과 그 시점의 관계·인물 읽기. 고치기는 OpController (snapshot.add, relation.* …). */
@RestController
@RequestMapping("/api")
public class SnapshotController {
    private final SnapshotService snapshots;
    private final AccessGuard guard;

    public SnapshotController(SnapshotService snapshots, AccessGuard guard) {
        this.snapshots = snapshots;
        this.guard = guard;
    }

    @GetMapping("/snapshots/{id}")
    public SnapshotDetail get(@PathVariable Long id) {
        guard.readSnapshot(id);
        return snapshots.get(id);
    }
}
