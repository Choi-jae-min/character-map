package com.example.charactermap.service;

import com.example.charactermap.domain.RelationLine;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.web.dto.CardDto;
import com.example.charactermap.web.dto.RelationDto;
import com.example.charactermap.web.dto.SnapshotDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 시점 읽기. 만들기·고치기는 OpService. */
@Service
@Transactional(readOnly = true)
public class SnapshotService {
    private final SnapshotRepository snapshots;

    public SnapshotService(SnapshotRepository snapshots) {
        this.snapshots = snapshots;
    }

    @Transactional(readOnly = true)
    public SnapshotDetail get(Long id) {
        Snapshot s = snapshots.getOrThrow(id);
        return new SnapshotDetail(s.getId(), s.getRev(), s.getMap().getId(), s.getName(), s.getEpisode(), s.getRelationsText(),
                s.getRelations().stream().map(RelationDto::of).toList(),
                s.getCards().stream().map(CardDto::of).toList(),
                labelColors(s));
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
