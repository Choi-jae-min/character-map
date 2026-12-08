package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.web.dto.WorkDetail;
import com.example.charactermap.web.dto.WorkSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 작품 만들기·찾기·조회·고치기. */
@Service
@Transactional
public class WorkService {
    private final WorkRepository works;

    public WorkService(WorkRepository works) {
        this.works = works;
    }

    /** q가 있으면 제목에 q가 들어간 작품만 (대소문자 무시). 같은 제목이 먼저 온다. */
    @Transactional(readOnly = true)
    public List<WorkSummary> list(String q) {
        if (q == null || q.isBlank()) {
            return works.findAllByOrderByCreatedAtAsc().stream().map(WorkSummary::of).toList();
        }
        String key = q.strip();
        return works.findByTitleContainingIgnoreCaseOrderByCreatedAtAsc(key).stream()
                .sorted((a, b) -> Boolean.compare(!a.getTitle().equalsIgnoreCase(key), !b.getTitle().equalsIgnoreCase(key)))
                .map(WorkSummary::of).toList();
    }

    @Transactional(readOnly = true)
    public List<WorkSummary> list() {
        return list(null);
    }

    /** 작품을 만들면 빈 시점 하나가 같이 생긴다. */
    public WorkDetail create(String title, String genre, String firstSnapshotName) {
        Work w = new Work(title.strip());
        w.setGenre(genre);
        w.addSnapshot(firstSnapshotName, "");
        return WorkDetail.of(works.save(w));
    }

    public WorkDetail create(String title, String firstSnapshotName) {
        return create(title, null, firstSnapshotName);
    }

    @Transactional(readOnly = true)
    public WorkDetail get(Long id) {
        return WorkDetail.of(works.getOrThrow(id));
    }

    /** 보낸 칸만 바꾼다. genre ""는 장르 지우기. */
    public WorkDetail update(Long id, String title, String genre) {
        Work w = works.getOrThrow(id);
        if (title != null) {
            if (title.isBlank()) throw new BadRequestException("작품 이름을 비울 수 없어요.");
            w.setTitle(title.strip());
        }
        if (genre != null) w.setGenre(genre);
        return WorkDetail.of(w);
    }

    public WorkDetail rename(Long id, String title) {
        return update(id, title, null);
    }
}
