package com.example.charactermap.service;

import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.web.dto.RelationDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 시점의 관계 목록 저장. */
@Service
@Transactional
public class RelationService {
    private final SnapshotRepository snapshots;

    public RelationService(SnapshotRepository snapshots) {
        this.snapshots = snapshots;
    }

    /** 관계 목록을 통째로 바꾼다. 관계에 나온 인물은 카드가 없으면 만든다. */
    public void replaceAll(Long snapshotId, List<RelationDto> list) {
        Snapshot s = snapshots.getOrThrow(snapshotId);
        s.touch();
        s.clearRelations();
        snapshots.flush();
        for (RelationDto d : list) {
            String a = d.a().strip();
            String b = d.b().strip();
            if (a.equals(b)) throw new BadRequestException("같은 인물끼리는 관계를 만들 수 없어요: " + a);
            s.addRelation().set(a, b,
                    d.kind() == null ? "one" : d.kind(),
                    d.label().strip(), d.color(), d.starred(),
                    d.status() == null ? "open" : d.status());
            s.card(a);
            s.card(b);
        }
    }
}
