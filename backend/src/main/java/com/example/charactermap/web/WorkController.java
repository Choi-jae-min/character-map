package com.example.charactermap.web;

import com.example.charactermap.service.WorkService;
import com.example.charactermap.web.dto.Requests.Title;
import com.example.charactermap.web.dto.WorkDetail;
import com.example.charactermap.web.dto.WorkSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 작품 */
@RestController
@RequestMapping("/api/works")
public class WorkController {
    private final WorkService works;

    public WorkController(WorkService works) {
        this.works = works;
    }

    @GetMapping
    public List<WorkSummary> list() {
        return works.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorkDetail create(@Valid @RequestBody Title body) {
        return works.create(body.title(), "처음");
    }

    @GetMapping("/{id}")
    public WorkDetail get(@PathVariable Long id) {
        return works.get(id);
    }

    @PatchMapping("/{id}")
    public WorkDetail rename(@PathVariable Long id, @Valid @RequestBody Title body) {
        return works.rename(id, body.title());
    }
}
