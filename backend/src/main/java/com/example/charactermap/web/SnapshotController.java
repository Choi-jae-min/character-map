package com.example.charactermap.web;

import com.example.charactermap.service.RelationService;
import com.example.charactermap.service.SnapshotService;
import com.example.charactermap.web.dto.RelationDto;
import com.example.charactermap.web.dto.Requests.CreateSnapshot;
import com.example.charactermap.web.dto.Requests.Name;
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

    public SnapshotController(SnapshotService snapshots, RelationService relations) {
        this.snapshots = snapshots;
        this.relations = relations;
    }

    @PostMapping("/works/{workId}/snapshots")
    @ResponseStatus(HttpStatus.CREATED)
    public SnapshotSummary create(@PathVariable Long workId, @Valid @RequestBody CreateSnapshot body) {
        return snapshots.create(workId, body.name(), body.copyFrom());
    }

    @GetMapping("/snapshots/{id}")
    public SnapshotDetail get(@PathVariable Long id) {
        return snapshots.get(id);
    }

    @PatchMapping("/snapshots/{id}")
    public SnapshotSummary rename(@PathVariable Long id, @Valid @RequestBody Name body) {
        return snapshots.rename(id, body.name());
    }

    /** 예전 저장 방식(관계 글). 화면이 한 줄씩 저장으로 옮긴 뒤 비울 때 쓴다. */
    @PutMapping("/snapshots/{id}/text")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateText(@PathVariable Long id, @RequestBody RelationsText body) {
        snapshots.updateText(id, body.relationsText());
    }

    @PutMapping("/snapshots/{id}/relations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replaceRelations(@PathVariable Long id, @RequestBody List<@Valid RelationDto> body) {
        relations.replaceAll(id, body);
    }
}
