package com.example.charactermap.web;

import com.example.charactermap.common.NotFoundException;
import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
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
    private final AccountRepository accounts;

    public MapController(MapService maps, AccountRepository accounts) {
        this.maps = maps;
        this.accounts = accounts;
    }

    /** 새 관계도. 계정 기능 전에는 주인이 운영자 계정이다. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MapDetail create(@Valid @RequestBody CreateMap body) {
        Account owner = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN)
                .orElseThrow(() -> new NotFoundException("운영자 계정이 없어요."));
        return maps.create(body.workId(), owner, MapService.FIRST_SNAPSHOT);
    }

    @GetMapping("/{id}")
    public MapDetail get(@PathVariable Long id) {
        return maps.get(id);
    }
}
