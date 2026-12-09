package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.web.dto.MapThumb;
import com.example.charactermap.web.dto.SnapshotSummary;
import com.example.charactermap.web.dto.WorkInfo;
import com.example.charactermap.web.dto.WorkPage;
import com.example.charactermap.web.dto.WorkPage.OpenMap;
import com.example.charactermap.web.dto.WorkSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** 공용 작품 정보: 만들기·찾기·조회·고치기 (정책 6장). */
@Service
@Transactional
public class WorkService {
    private final WorkRepository works;
    private final MapRepository maps;

    public WorkService(WorkRepository works, MapRepository maps) {
        this.works = works;
        this.maps = maps;
    }

    /** q가 있으면 제목에 q가 들어간 작품만 (대소문자 무시). 같은 제목이 먼저 온다. */
    @Transactional(readOnly = true)
    public List<WorkSummary> list(String q) {
        List<Work> found;
        if (q == null || q.isBlank()) {
            found = works.findAllByOrderByCreatedAtAsc();
        } else {
            String key = q.strip();
            found = works.findByTitleContainingIgnoreCaseOrderByCreatedAtAsc(key).stream()
                    .sorted((a, b) -> Boolean.compare(!a.getTitle().equalsIgnoreCase(key), !b.getTitle().equalsIgnoreCase(key)))
                    .toList();
        }
        return found.stream().map(this::summary).toList();
    }

    private WorkSummary summary(Work w) {
        List<RelMap> open = maps.findOpenByWork(w.getId());
        MapThumb thumb = open.stream()
                .max(Comparator.comparing(RelMap::getUpdatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(RelMap::getId))
                .map(HomeService::recent)
                .map(MapThumb::of)
                .orElse(null);
        return new WorkSummary(w.getId(), w.getTitle(), w.getGenre(), open.size(), thumb);
    }

    /** 작품 페이지: 전체 공개 관계도를 회차 순으로 (회차가 없는 관계도는 맨 뒤). 비회원도 본다. */
    @Transactional(readOnly = true)
    public WorkPage page(Long id) {
        Work w = works.getOrThrow(id);
        List<OpenMap> list = maps.findOpenByWork(id).stream()
                .map(m -> new OpenMap(m.getId(), topEpisode(m), m.getSnapshots().stream().map(SnapshotSummary::of).toList()))
                .sorted(Comparator.comparing(OpenMap::episode, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(OpenMap::mapId))
                .toList();
        return new WorkPage(WorkInfo.of(w), list);
    }

    private static Integer topEpisode(RelMap m) {
        return m.getSnapshots().stream().map(Snapshot::getEpisode).filter(Objects::nonNull)
                .max(Integer::compare).orElse(null);
    }

    public WorkInfo create(String title, String genre) {
        if (title == null || title.isBlank()) throw new BadRequestException("작품 이름을 비울 수 없어요.");
        Work w = new Work(title.strip());
        w.setGenre(genre);
        return WorkInfo.of(works.save(w));
    }

    @Transactional(readOnly = true)
    public WorkInfo get(Long id) {
        return WorkInfo.of(works.getOrThrow(id));
    }

    /** 보낸 칸만 바꾼다. genre ""는 장르 지우기. */
    public WorkInfo update(Long id, String title, String genre) {
        Work w = works.getOrThrow(id);
        if (title != null) {
            if (title.isBlank()) throw new BadRequestException("작품 이름을 비울 수 없어요.");
            w.setTitle(title.strip());
        }
        if (genre != null) w.setGenre(genre);
        return WorkInfo.of(w);
    }
}
