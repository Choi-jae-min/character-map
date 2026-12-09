package com.example.charactermap.service;

import com.example.charactermap.domain.RelMap;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.web.dto.MapBrief;
import com.example.charactermap.web.dto.MapDetail;
import com.example.charactermap.web.dto.SnapshotSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관계도 만들기·조회. 관계도는 작품 하나를 가리키고, 처음 만들면 빈 시점 하나가 같이 생긴다. */
@Service
@Transactional
public class MapService {
    public static final String FIRST_SNAPSHOT = "처음";

    private final MapRepository maps;
    private final WorkRepository works;
    private final AccountRepository accounts;

    public MapService(MapRepository maps, WorkRepository works, AccountRepository accounts) {
        this.maps = maps;
        this.works = works;
        this.accounts = accounts;
    }

    public MapDetail create(Long workId, Long ownerId, String firstSnapshot) {
        RelMap m = new RelMap(works.getOrThrow(workId), accounts.findById(ownerId).orElseThrow());
        m.addSnapshot(firstSnapshot, "");
        return MapDetail.of(maps.save(m), "owner");
    }

    @Transactional(readOnly = true)
    public MapDetail get(Long id, AccessGuard.Role role) {
        return MapDetail.of(maps.getOrThrow(id), role.name().toLowerCase());
    }

    /** 확인 창용: 작품 이름과 시점 이름·회차만. */
    @Transactional(readOnly = true)
    public MapBrief brief(Long id, AccessGuard.Role role) {
        RelMap m = maps.getOrThrow(id);
        return new MapBrief(m.getId(), m.getWork().getId(), m.getWork().getTitle(), role.name().toLowerCase(),
                m.getSnapshots().stream().map(SnapshotSummary::of).toList());
    }
}
