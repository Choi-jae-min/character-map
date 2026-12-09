package com.example.charactermap.access;

import com.example.charactermap.domain.CharacterCard;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.support.ApiTest;
import com.example.charactermap.support.Fill;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 사진 한 장을 줄 때 그 시점의 다른 카드(사진 bytea 포함)를 읽지 않는다.
 * 예전에는 시점의 카드를 모두 읽어서, 카드가 N장이면 사진 N장을 DB에서 꺼냈다 (docs/load/verify.md 2절).
 */
class PhotoReadTest extends ApiTest {
    @Autowired SnapshotRepository snapshots;
    @Autowired TransactionTemplate tx;
    @Autowired EntityManagerFactory emf;

    @Test
    void photoReadsOnlyThatCard() throws Exception {
        long[] ids = new long[1];
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("사진 읽기")), member("photo"));
            m.addSnapshot("처음", "");
            m.setVisibility(Visibility.PUBLIC);
            maps.save(m);
            ids[0] = m.getSnapshots().get(0).getId();
        });
        long snapId = ids[0];
        Fill fill = new Fill(tx, snapshots);
        for (int i = 0; i < 10; i++) fill.photo(snapId, "인물" + i, new byte[30_000], "image/jpeg");
        fill.photo(snapId, "가", new byte[]{7, 8, 9}, "image/png");

        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        try {
            byte[] got = mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가"))
                    .andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/png"))
                    .andReturn().getResponse().getContentAsByteArray();
            assertThat(got).containsExactly(7, 8, 9);
            assertThat(stats.getEntityStatistics(CharacterCard.class.getName()).getLoadCount())
                    .as("카드 엔티티(사진 bytea 포함)를 읽은 수").isZero();
            assertThat(stats.getCollectionLoadCount()).as("시점의 카드 목록을 읽은 수").isZero();

            // 없는 인물·사진 없는 인물은 404
            mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "없음")).andExpect(status().isNotFound());
        } finally {
            stats.setStatisticsEnabled(false);
        }
    }
}
