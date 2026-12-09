package com.example.charactermap.service;

import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.web.dto.HomeDto;
import com.example.charactermap.web.dto.HomeDto.MyMap;
import com.example.charactermap.web.dto.MapThumb;
import com.example.charactermap.web.dto.HomeDto.Stats;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 홈 화면 "내 관계도" 목록과 숫자 (정책 11장). */
@Service
@Transactional(readOnly = true)
public class HomeService {
    private final MapRepository maps;
    private final MemberRepository members;
    private final ShareService share;

    public HomeService(MapRepository maps, MemberRepository members, ShareService share) {
        this.maps = maps;
        this.members = members;
        this.share = share;
    }

    /** 숫자는 내가 작성한 관계도로만 센다. */
    public HomeDto home(Long userId) {
        if (userId == null) return new HomeDto(new Stats(0, 0, 0), List.of(), List.of(), List.of());
        Mine mine = summarize(maps.findByOwnerIdOrderByUpdatedAtDesc(userId));
        List<MyMap> joined = summarize(members.mapsOf(userId)).maps();
        return new HomeDto(mine.stats(), mine.maps(), joined, share.received(userId));
    }

    record Mine(Stats stats, List<MyMap> maps) {}

    static Mine summarize(List<RelMap> list) {
        List<MyMap> out = new ArrayList<>();
        Set<Long> works = new HashSet<>();
        int people = 0, relations = 0;
        for (RelMap m : list) {
            MyMap c = card(m);
            if (c == null) continue;
            people += c.people();
            relations += c.relations();
            works.add(m.getWork().getId());
            out.add(c);
        }
        out.sort(Comparator.comparing(MyMap::updatedAt).reversed());
        return new Mine(new Stats(people, relations, works.size()), out);
    }

    /** 관계도 카드 하나: 그 관계도에서 가장 최근에 고친 시점으로. */
    static MyMap card(RelMap m) {
        Snapshot s = recent(m);
        if (s == null) return null;
        return new MyMap(m.getId(), m.getWork().getId(), m.getWork().getTitle(), m.getWork().getGenre(),
                s.getId(), s.getName(), s.getEpisode(), s.peopleCount(), s.getRelations().size(),
                editedAt(m, s), m.getVisibility().name().toLowerCase(), m.getOwner().getUsername(), m.isHidden(),
                MapThumb.of(s));
    }

    /** 관계도에서 가장 최근에 고친 시점. 고친 때가 같거나 없으면 나중 시점. */
    static Snapshot recent(RelMap m) {
        Snapshot best = null;
        for (Snapshot s : m.getSnapshots()) {
            if (best == null || !editedAt(m, s).isBefore(editedAt(m, best))) best = s;
        }
        return best;
    }

    // 고친 때가 비어 있는 예전 행은 관계도를 만든 때로 본다
    private static LocalDateTime editedAt(RelMap m, Snapshot s) {
        if (s.getUpdatedAt() != null) return s.getUpdatedAt();
        return m.getCreatedAt() != null ? m.getCreatedAt() : LocalDateTime.MIN;
    }
}
