package com.example.charactermap.web;

import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.WorkService;
import com.example.charactermap.web.dto.Requests.CreateWork;
import com.example.charactermap.web.dto.WorkInfo;
import com.example.charactermap.web.dto.WorkPage;
import com.example.charactermap.web.dto.WorkSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 작품 정보 (정책 6장): 누구나 찾고, 회원은 등록한다. 같은 이름이어도 만들 때마다 따로인 작품이다.
 * 고치는 API는 없다. 운영자도 고칠 수 없고, 문제가 있으면 강제 삭제(/api/admin)만 한다 (2026-12-10 결정).
 */
@RestController
@RequestMapping("/api/works")
public class WorkController {
    private final WorkService works;

    public WorkController(WorkService works) {
        this.works = works;
    }

    /** 작품 목록. q가 있으면 제목으로 찾기 */
    @GetMapping
    public List<WorkSummary> list(@RequestParam(required = false) String q) {
        return works.list(q);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorkInfo create(@Valid @RequestBody CreateWork body) {
        AccessGuard.requireNotAdmin();
        return works.create(body.title(), body.genre());
    }

    @GetMapping("/{id}")
    public WorkInfo get(@PathVariable Long id) {
        return works.get(id);
    }

    /** 작품 페이지: 전체 공개 관계도 목록 (시점 이름·회차만). 비회원도 본다. */
    @GetMapping("/{id}/maps")
    public WorkPage page(@PathVariable Long id) {
        return works.page(id);
    }
}
