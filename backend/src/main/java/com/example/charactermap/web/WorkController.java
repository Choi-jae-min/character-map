package com.example.charactermap.web;

import com.example.charactermap.service.AccessGuard;
import com.example.charactermap.service.WorkService;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.web.dto.Requests.CreateWork;
import com.example.charactermap.web.dto.Requests.UpdateWork;
import com.example.charactermap.web.dto.WorkInfo;
import com.example.charactermap.web.dto.WorkPage;
import com.example.charactermap.web.dto.WorkSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 작품 정보 (정책 6장): 누구나 찾고, 회원은 등록한다. 같은 이름이어도 만들 때마다 따로인 작품이고 만든 회원이 주인이다.
 * 이름·장르는 주인과 그 작품 관계도의 공동작업자만 고친다 (PATCH). 운영자는 고치지 않고 강제 삭제(/api/admin)만 한다.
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
        return works.create(body.title(), body.genre(), CurrentUser.require().id());
    }

    /** 이름·장르 고치기: 주인·공동작업자만 (운영자·다른 회원 403). */
    @PatchMapping("/{id}")
    public WorkInfo update(@PathVariable Long id, @Valid @RequestBody UpdateWork body) {
        return works.update(id, body.title(), body.genre(), CurrentUser.require());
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
