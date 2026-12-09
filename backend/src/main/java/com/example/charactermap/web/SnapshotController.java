package com.example.charactermap.web;

import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.RelationService;
import com.example.charactermap.service.SnapshotService;
import com.example.charactermap.web.dto.RelationDto;
import com.example.charactermap.web.dto.Requests.CreateSnapshot;
import com.example.charactermap.web.dto.Requests.UpdateSnapshot;
import com.example.charactermap.web.dto.Requests.RelationsText;
import com.example.charactermap.web.dto.SnapshotDetail;
import com.example.charactermap.web.dto.SnapshotSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 시점과 그 시점의 관계 목록 */
@RestController
@RequestMapping("/api")
public class SnapshotController {
    private final SnapshotService snapshots;
    private final RelationService relations;
    private final AccessGuard guard;

    public SnapshotController(SnapshotService snapshots, RelationService relations, AccessGuard guard) {
        this.snapshots = snapshots;
        this.relations = relations;
        this.guard = guard;
    }

    @PostMapping("/maps/{mapId}/snapshots")
    @ResponseStatus(HttpStatus.CREATED)
    public SnapshotSummary create(@PathVariable Long mapId, @Valid @RequestBody CreateSnapshot body) {
        guard.edit(mapId);
        return snapshots.create(mapId, body.name(), body.copyFrom(), body.episode());
    }

    @GetMapping("/snapshots/{id}")
    public SnapshotDetail get(@PathVariable Long id) {
        guard.readSnapshot(id);
        return snapshots.get(id);
    }

    @PatchMapping("/snapshots/{id}")
    public SnapshotSummary update(@PathVariable Long id, @Valid @RequestBody UpdateSnapshot body) {
        guard.editSnapshot(id);
        return snapshots.update(id, body.name(), body.episode(), Boolean.TRUE.equals(body.clearEpisode()));
    }

    /** 예전 저장 방식(관계 글). 화면이 한 줄씩 저장으로 옮긴 뒤 비울 때 쓴다. */
    @PutMapping("/snapshots/{id}/text")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateText(@PathVariable Long id, @RequestBody RelationsText body) {
        guard.editSnapshot(id);
        snapshots.updateText(id, body.relationsText());
    }

    @PutMapping("/snapshots/{id}/relations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replaceRelations(@PathVariable Long id, @RequestBody List<@Valid RelationDto> body) {
        guard.editSnapshot(id);
        relations.replaceAll(id, body);
    }
}
