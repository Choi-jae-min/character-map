package com.example.charactermap.live;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.OpRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.security.Login;
import com.example.charactermap.service.OpService;
import com.example.charactermap.web.dto.Op;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Limit;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/** 여러 사람이 동시에 보낼 때: 순서 번호가 겹치거나 빠지지 않고, 같은 줄은 한 사람만 이긴다. */
@SpringBootTest
class OpRaceTest {
    @Autowired OpService ops;
    @Autowired OpRepository log;
    @Autowired MapRepository maps;
    @Autowired WorkRepository works;
    @Autowired AccountRepository accounts;
    @Autowired TransactionTemplate tx;
    @Autowired JsonMapper json;

    private Op op(Map<String, Object> f) {
        return json.convertValue(f, Op.class);
    }

    @RepeatedTest(3)
    void parallelOpsGetDistinctSeqAndOneWinnerPerLine() throws Exception {
        // 작성자 회원 (운영자는 고칠 수 없다)
        String name = "race_" + System.nanoTime() % 1_000_000_000;
        Account admin = Account.signUp(name, name + "@example.com", "x", "2026-12-09-draft");
        admin.verifyEmail();
        accounts.save(admin);
        long[] ids = new long[2];
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("동시 시험")), admin);
            m.addSnapshot("처음", "");
            maps.save(m);
            ids[0] = m.getId();
            ids[1] = m.getSnapshots().get(0).getId();
        });
        long mapId = ids[0];
        String first = ops.applyAs(mapId, admin.getId(), name, op(Map.of("clientOpId", "r0", "type", "relation.add",
                "snapshotId", ids[1], "a", "가", "b", "나", "label", "친구")));
        long rel = json.readTree(first).path("data").path("relation").path("id").asLong();

        int n = 8;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int k = i;
            results.add(pool.submit(() -> {
                go.await();
                // 화면 요청과 같은 길(권한 확인 → 잠금)로. 권한 확인이 먼저 읽은 관계도로 seq를 정하면 겹친다.
                var auth = new UsernamePasswordAuthenticationToken(Login.of(admin), null, List.of());
                SecurityContextHolder.getContext().setAuthentication(auth);
                try {
                    // 절반은 같은 줄을 rev 1로 고치고, 절반은 새 줄을 더한다
                    Op o = k % 2 == 0
                            ? op(Map.of("clientOpId", "u" + k, "type", "relation.update", "id", rel, "rev", 1, "label", "고침" + k))
                            : op(Map.of("clientOpId", "a" + k, "type", "relation.add", "snapshotId", ids[1], "a", "가", "b", "다" + k, "label", "새 줄"));
                    ops.apply(mapId, admin.getId(), name, o);
                    return k % 2 == 0 ? "won" : "added";
                } catch (ApiError e) {
                    return e.getCode();
                } finally {
                    SecurityContextHolder.clearContext();
                }
            }));
        }
        go.countDown();
        List<String> out = new ArrayList<>();
        for (Future<String> f : results) out.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(out).filteredOn("won"::equals).hasSize(1);
        assertThat(out).filteredOn("CONFLICT"::equals).hasSize(3);
        assertThat(out).filteredOn("added"::equals).hasSize(4);
        // 1(첫 줄) + 이긴 고치기 1 + 새 줄 4 = 6, 1부터 빠짐없이
        var seqs = log.findByMapIdAndSeqGreaterThanOrderBySeqAsc(mapId, 0, Limit.of(100)).stream().map(o -> o.getSeq()).toList();
        assertThat(seqs).containsExactly(1L, 2L, 3L, 4L, 5L, 6L);
        assertThat(maps.findById(mapId).orElseThrow().getVersion()).isEqualTo(6);
    }
}
