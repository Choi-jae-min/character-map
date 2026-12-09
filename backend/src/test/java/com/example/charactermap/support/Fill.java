package com.example.charactermap.support;

import com.example.charactermap.domain.CharacterCard;
import com.example.charactermap.domain.Snapshot;
import com.example.charactermap.repository.CardPhotos;
import com.example.charactermap.repository.SnapshotRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 시험 준비용: API를 거치지 않고 DB에 바로 넣는다. */
public record Fill(TransactionTemplate tx, SnapshotRepository snapshots) {
    public void photo(long snapId, String name, byte[] bytes, String type) {
        // 앱과 같은 길: 메타데이터는 엔티티로, 바이트는 CardPhotos(JDBC)로.
        JpaTransactionManager jpa = (JpaTransactionManager) tx.getTransactionManager();
        CardPhotos photos = new CardPhotos(new JdbcTemplate(jpa.getDataSource()));
        tx.executeWithoutResult(t -> {
            CharacterCard c = snapshots.getOrThrow(snapId).card(name);
            c.setPhotoMeta(bytes == null ? null : type);
            EntityManagerFactoryUtils.getTransactionalEntityManager(jpa.getEntityManagerFactory()).flush();
            photos.write(c.getId(), bytes);
        });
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
