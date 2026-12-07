package com.example.charactermap.service;

import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.web.dto.WorkDetail;
import com.example.charactermap.web.dto.WorkSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 작품 만들기·조회·이름 바꾸기. */
@Service
@Transactional
public class WorkService {
    private final WorkRepository works;

    public WorkService(WorkRepository works) {
        this.works = works;
    }

    @Transactional(readOnly = true)
    public List<WorkSummary> list() {
        return works.findAllByOrderByCreatedAtAsc().stream().map(WorkSummary::of).toList();
    }

    /** 작품을 만들면 빈 시점 하나가 같이 생긴다. */
    public WorkDetail create(String title, String firstSnapshotName) {
        Work w = new Work(title.strip());
        w.addSnapshot(firstSnapshotName, "");
        return WorkDetail.of(works.save(w));
    }

    @Transactional(readOnly = true)
    public WorkDetail get(Long id) {
        return WorkDetail.of(works.getOrThrow(id));
    }

    public WorkDetail rename(Long id, String title) {
        Work w = works.getOrThrow(id);
        w.setTitle(title.strip());
        return WorkDetail.of(w);
    }
}
