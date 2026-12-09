package com.example.charactermap.support;

import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.repository.SnapshotRepository;
import org.springframework.transaction.support.TransactionTemplate;

/** 시험 준비용: API를 거치지 않고 DB에 바로 넣는다. */
public record Fill(TransactionTemplate tx, SnapshotRepository snapshots) {
    public void photo(long snapId, String name, byte[] bytes, String type) {
        tx.executeWithoutResult(t -> snapshots.getOrThrow(snapId).card(name).setPhoto(bytes, type));
    }

    public void relation(long snapId, String a, String b, String label) {
        tx.executeWithoutResult(t -> {
            Snapshot s = snapshots.getOrThrow(snapId);
            s.addRelation().set(a, b, "one", label, "blue", false, "open");
            s.card(a);
            s.card(b);
            s.touch();
        });
    }
}
