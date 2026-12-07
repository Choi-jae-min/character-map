package com.example.charactermap.web;

import com.example.charactermap.service.MapService;
import com.example.charactermap.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MapController {
    private final MapService service;

    public MapController(MapService service) {
        this.service = service;
    }

    // ---- 작품 ----

    @GetMapping("/works")
    public List<WorkSummary> works() {
        return service.listWorks();
    }

    @PostMapping("/works")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkDetail createWork(@Valid @RequestBody CreateWork body) {
        return service.createWork(body.title(), "처음");
    }

    @GetMapping("/works/{id}")
    public WorkDetail work(@PathVariable Long id) {
        return service.getWork(id);
    }

    @PatchMapping("/works/{id}")
    public WorkDetail renameWork(@PathVariable Long id, @Valid @RequestBody RenameWork body) {
        return service.renameWork(id, body.title());
    }

    // ---- 시점 ----

    @PostMapping("/works/{id}/snapshots")
    @ResponseStatus(HttpStatus.CREATED)
    public SnapshotSummary createSnapshot(@PathVariable Long id, @Valid @RequestBody CreateSnapshot body) {
        return service.createSnapshot(id, body.name(), body.copyFrom());
    }

    @GetMapping("/snapshots/{id}")
    public SnapshotDetail snapshot(@PathVariable Long id) {
        return service.getSnapshot(id);
    }

    @PatchMapping("/snapshots/{id}")
    public SnapshotSummary renameSnapshot(@PathVariable Long id, @Valid @RequestBody RenameSnapshot body) {
        return service.renameSnapshot(id, body.name());
    }

    /** 예전 저장 방식(관계 글). 화면이 한 줄씩 저장으로 옮긴 뒤 비울 때 쓴다. */
    @PutMapping("/snapshots/{id}/text")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateText(@PathVariable Long id, @RequestBody UpdateText body) {
        service.updateText(id, body.relationsText());
    }

    @PutMapping("/snapshots/{id}/relations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replaceRelations(@PathVariable Long id, @RequestBody List<@Valid RelationDto> body) {
        service.replaceRelations(id, body);
    }

    // ---- 인물 카드 ----

    @PutMapping("/snapshots/{id}/cards")
    public CardDto updateCard(@PathVariable Long id, @Valid @RequestBody UpdateCard body) {
        return service.updateCard(id, body);
    }

    @DeleteMapping("/snapshots/{id}/cards")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCard(@PathVariable Long id, @RequestParam String name) {
        service.deleteCard(id, name);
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

    @PutMapping("/snapshots/{id}/photo")
    public Map<String, Integer> savePhoto(@PathVariable Long id, @RequestParam String name, @RequestBody byte[] body,
                                          @RequestHeader(HttpHeaders.CONTENT_TYPE) String type) {
        return Map.of("photoVersion", service.savePhoto(id, name, body, type));
    }

    @DeleteMapping("/snapshots/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long id, @RequestParam String name) {
        service.deletePhoto(id, name);
    }

    @GetMapping("/snapshots/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id, @RequestParam String name) {
        return service.photo(id, name)
                .map(p -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(p.type()))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
                        .body(p.bytes()))
                .orElse(ResponseEntity.notFound().build());
    }

    // ---- 소속 ----

    @PostMapping("/works/{id}/affiliations")
    public AffiliationDto addAffiliation(@PathVariable Long id, @Valid @RequestBody AffiliationName body) {
        return service.addAffiliation(id, body.name());
    }

    @PatchMapping("/affiliations/{id}")
    public AffiliationDto renameAffiliation(@PathVariable Long id, @Valid @RequestBody AffiliationName body) {
        return service.renameAffiliation(id, body.name());
    }

    @DeleteMapping("/affiliations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAffiliation(@PathVariable Long id) {
        service.deleteAffiliation(id);
    }
}
