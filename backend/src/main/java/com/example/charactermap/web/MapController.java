package com.example.charactermap.web;

import com.example.charactermap.service.MapService;
import com.example.charactermap.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MapController {
    private final MapService service;

    public MapController(MapService service) {
        this.service = service;
    }

    @GetMapping("/works")
    public List<WorkSummary> works() {
        return service.listWorks();
    }

    @PostMapping("/works")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkDetail createWork(@Valid @RequestBody CreateWork body) {
        return service.createWork(body.title(), "처음", "");
    }

    @GetMapping("/works/{id}")
    public WorkDetail work(@PathVariable Long id) {
        return service.getWork(id);
    }

    @PatchMapping("/works/{id}")
    public WorkDetail renameWork(@PathVariable Long id, @Valid @RequestBody RenameWork body) {
        return service.renameWork(id, body.title());
    }

    @GetMapping("/snapshots/{id}")
    public SnapshotDetail snapshot(@PathVariable Long id) {
        return service.getSnapshot(id);
    }

    @PutMapping("/snapshots/{id}/text")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateText(@PathVariable Long id, @RequestBody UpdateText body) {
        service.updateText(id, body.relationsText());
    }

    @PutMapping("/snapshots/{id}/positions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void savePositions(@PathVariable Long id, @RequestBody List<@Valid Position> body) {
        service.savePositions(id, body);
    }

    @DeleteMapping("/snapshots/{id}/positions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearPositions(@PathVariable Long id) {
        service.clearPositions(id);
    }
}
