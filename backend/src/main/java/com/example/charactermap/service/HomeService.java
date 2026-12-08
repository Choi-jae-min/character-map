package com.example.charactermap.service;

import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.web.dto.HomeDto;
import com.example.charactermap.web.dto.HomeDto.MyMap;
import com.example.charactermap.web.dto.HomeDto.Stats;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 홈 화면 "내 관계도" 목록과 숫자 (정책 11장). */
@Service
@Transactional(readOnly = true)
public class HomeService {
    private final WorkRepository works;

    public HomeService(WorkRepository works) {
        this.works = works;
    }

    public HomeDto home() {
        List<MyMap> maps = new ArrayList<>();
        int people = 0, relations = 0;
        for (Work w : works.findAllByOrderByCreatedAtAsc()) {
            Snapshot s = recent(w);
            if (s == null) continue;
            int p = s.peopleCount();
            int r = s.getRelations().size();
            people += p;
            relations += r;
            maps.add(new MyMap(w.getId(), w.getTitle(), w.getGenre(), s.getId(), s.getName(), p, r,
                    editedAt(w, s), "private"));
        }
        maps.sort(Comparator.comparing(MyMap::updatedAt).reversed());
        return new HomeDto(new Stats(people, relations, maps.size()), maps);
    }

    /** 작품에서 가장 최근에 고친 시점. 고친 때가 같거나 없으면 나중 시점. */
    private static Snapshot recent(Work w) {
        Snapshot best = null;
        for (Snapshot s : w.getSnapshots()) {
            if (best == null || !editedAt(w, s).isBefore(editedAt(w, best))) best = s;
        }
        return best;
    }

    // 고친 때가 비어 있는 예전 행은 작품을 만든 때로 본다
    private static LocalDateTime editedAt(Work w, Snapshot s) {
        if (s.getUpdatedAt() != null) return s.getUpdatedAt();
        return w.getCreatedAt() != null ? w.getCreatedAt() : LocalDateTime.MIN;
    }
}
