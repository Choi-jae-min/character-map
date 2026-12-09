package com.example.charactermap.web;

import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.WorkService;
import com.example.charactermap.web.dto.Requests.CreateWork;
import com.example.charactermap.web.dto.Requests.UpdateWork;
import com.example.charactermap.web.dto.WorkInfo;
import com.example.charactermap.web.dto.WorkSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 공용 작품 정보 (정책 6장): 누구나 찾고, 회원은 등록하고, 고치기는 운영자만. */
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
        return works.create(body.title(), body.genre());
    }

    @GetMapping("/{id}")
    public WorkInfo get(@PathVariable Long id) {
        return works.get(id);
    }

    @PatchMapping("/{id}")
    public WorkInfo update(@PathVariable Long id, @Valid @RequestBody UpdateWork body) {
        AccessGuard.requireAdmin();
        return works.update(id, body.title(), body.genre());
    }
}
