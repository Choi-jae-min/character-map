package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.RelationLine;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.web.dto.CardDto;
import com.example.charactermap.web.dto.RelationDto;
import com.example.charactermap.web.dto.SnapshotDetail;
import com.example.charactermap.web.dto.SnapshotSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 시점 만들기(복사)·조회·이름과 회차 바꾸기. */
@Service
@Transactional
public class SnapshotService {
    private final MapRepository maps;
    private final SnapshotRepository snapshots;

    public SnapshotService(MapRepository maps, SnapshotRepository snapshots) {
        this.maps = maps;
        this.snapshots = snapshots;
    }

    /** 새 시점. copyFrom이 있으면 그 시점(관계, 위치, 색, 별표, 소속, 사진)을 복사한다. */
    public SnapshotSummary create(Long mapId, String name, Long copyFrom, Integer episode) {
        RelMap m = maps.getOrThrow(mapId);
        Snapshot s;
        if (copyFrom != null) {
            Snapshot from = snapshots.getOrThrow(copyFrom);
            if (!from.getMap().getId().equals(mapId)) throw new BadRequestException("다른 관계도의 시점은 복사할 수 없어요.");
            s = m.copySnapshot(from, name.strip());
        } else {
            s = m.addSnapshot(name.strip(), "");
        }
        s.setEpisode(episode);
        s.touch();
        maps.flush();
        return SnapshotSummary.of(s);
    }

    /** 보낸 칸만 바꾼다. clearEpisode면 회차를 비운다. */
    public SnapshotSummary update(Long id, String name, Integer episode, boolean clearEpisode) {
        Snapshot s = snapshots.getOrThrow(id);
        if (name != null) {
            if (name.isBlank()) throw new BadRequestException("시점 이름을 비울 수 없어요.");
            s.setName(name.strip());
        }
        if (clearEpisode) s.setEpisode(null);
        else if (episode != null) s.setEpisode(episode);
        s.touch();
        return SnapshotSummary.of(s);
    }

    @Transactional(readOnly = true)
    public SnapshotDetail get(Long id) {
        Snapshot s = snapshots.getOrThrow(id);
        return new SnapshotDetail(s.getId(), s.getMap().getId(), s.getName(), s.getEpisode(), s.getRelationsText(),
                s.getRelations().stream().map(RelationDto::of).toList(),
                s.getCards().stream().map(CardDto::of).toList(),
                labelColors(s));
    }

    /** 예전 저장 방식(관계 글). 화면이 한 줄씩 저장으로 옮긴 뒤 비울 때 쓴다. */
    public void updateText(Long id, String text) {
        Snapshot s = snapshots.getOrThrow(id);
        s.setRelationsText(text == null ? "" : text);
        s.touch();
    }

    // 관계 이름마다 고른 색. 지금 시점의 색이 가장 우선이고, 그다음은 나중 시점 순.
    private static Map<String, String> labelColors(Snapshot current) {
        Map<String, String> out = new LinkedHashMap<>();
        List<Snapshot> all = new ArrayList<>(current.getMap().getSnapshots());
        all.remove(current);
        all.add(current);
        for (Snapshot s : all) {
            for (RelationLine r : s.getRelations()) {
                if (r.getColor() != null) out.put(r.getLabel(), r.getColor());
            }
        }
        return out;
    }
}
