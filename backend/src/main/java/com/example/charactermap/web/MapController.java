package com.example.charactermap.web;

import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.MapService;
import com.example.charactermap.web.dto.MapDetail;
import com.example.charactermap.web.dto.Requests.CreateMap;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 관계도 (작품 하나에 여러 개) */
@RestController
@RequestMapping("/api/maps")
public class MapController {
    private final MapService maps;
    private final AccessGuard guard;

    public MapController(MapService maps, AccessGuard guard) {
        this.maps = maps;
        this.guard = guard;
    }

    /** 새 관계도. 만든 사람이 작성자이고 비공개로 시작한다. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MapDetail create(@Valid @RequestBody CreateMap body) {
        return maps.create(body.workId(), CurrentUser.require().id(), MapService.FIRST_SNAPSHOT);
    }

    /** 멤버이거나 전체 공개일 때만. 아니면 404. */
    @GetMapping("/{id}")
    public MapDetail get(@PathVariable Long id) {
        return maps.get(id, guard.read(id));
    }
}
