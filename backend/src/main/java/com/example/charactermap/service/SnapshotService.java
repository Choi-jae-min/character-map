package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.RelationLine;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.repository.WorkRepository;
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

/** 시점 만들기(복사)·조회·이름 바꾸기. */
@Service
@Transactional
public class SnapshotService {
    private final WorkRepository works;
    private final SnapshotRepository snapshots;

    public SnapshotService(WorkRepository works, SnapshotRepository snapshots) {
        this.works = works;
        this.snapshots = snapshots;
    }

    /** 새 시점. copyFrom이 있으면 그 시점(관계, 위치, 색, 별표, 소속, 사진)을 복사한다. */
    public SnapshotSummary create(Long workId, String name, Long copyFrom) {
        Work w = works.getOrThrow(workId);
        Snapshot s;
        if (copyFrom != null) {
            Snapshot from = snapshots.getOrThrow(copyFrom);
            if (!from.getWork().getId().equals(workId)) throw new BadRequestException("다른 작품의 시점은 복사할 수 없어요.");
            s = w.copySnapshot(from, name.strip());
        } else {
            s = w.addSnapshot(name.strip(), "");
        }
        works.flush();
        return SnapshotSummary.of(s);
    }

    public SnapshotSummary rename(Long id, String name) {
        Snapshot s = snapshots.getOrThrow(id);
        s.setName(name.strip());
        s.touch();
        return SnapshotSummary.of(s);
    }

    @Transactional(readOnly = true)
    public SnapshotDetail get(Long id) {
        Snapshot s = snapshots.getOrThrow(id);
        return new SnapshotDetail(s.getId(), s.getWork().getId(), s.getName(), s.getRelationsText(),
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
        List<Snapshot> all = new ArrayList<>(current.getWork().getSnapshots());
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
