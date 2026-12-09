package com.example.charactermap.share;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Invite;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.InviteRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.service.ShareService;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 정원 3명 동시 수락 (정책 5장): 초대 6장을 동시에 수락해도 공동작업자는 2명만 들어간다.
 * H2로 돌고, RacePostgresTest가 같은 시험을 Postgres 16에서 돌린다.
 */
@SpringBootTest
class RaceTest {
    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired ShareService share;
    @Autowired AccountRepository accounts;
    @Autowired WorkRepository works;
    @Autowired MapRepository maps;
    @Autowired InviteRepository invites;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate db;

    private Account account(String p) {
        String n = p + "_" + SEQ.incrementAndGet() + "_" + System.nanoTime() % 100000;
        Account a = Account.signUp(n, n + "@example.com", "x", "v");
        a.verifyEmail();
        return accounts.save(a);
    }

    @RepeatedTest(3)
    void manyAcceptAtOnceButOnlyTwoJoin() throws Exception {
        Account owner = account("own");
        List<Account> guests = new ArrayList<>();
        for (int i = 0; i < 6; i++) guests.add(account("g"));
        List<Long> ids = new ArrayList<>();
        long[] mapId = new long[1];
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("동시 수락")), owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            mapId[0] = m.getId();
            for (Account g : guests) ids.add(invites.save(new Invite(m, g)).getId());
        });

        ExecutorService pool = Executors.newFixedThreadPool(guests.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < guests.size(); i++) {
            long inviteId = ids.get(i), userId = guests.get(i).getId();
            results.add(pool.submit(() -> {
                go.await();
                try {
                    share.accept(inviteId, userId);
                    return "ok";
                } catch (ApiError e) {
                    return e.getCode();
                }
            }));
        }
        go.countDown();
        List<String> got = new ArrayList<>();
        for (Future<String> f : results) got.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(got).filteredOn("ok"::equals).hasSize(2);
        assertThat(got).filteredOn("FULL"::equals).hasSize(4);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM map_member WHERE map_id = ?", Long.class, mapId[0])).isEqualTo(2);
        assertThat(db.queryForList("SELECT seat FROM map_member WHERE map_id = ? ORDER BY seat", Integer.class, mapId[0]))
                .containsExactly(1, 2);
    }

    /** 잠금을 빼먹은 코드가 생겨도 DB 제약이 막는다: 같은 자리 두 번, 3번 자리. */
    @Test
    void seatConstraintBlocksAFourthPerson() {
        Account owner = account("own"), a = account("a"), b = account("b");
        long[] mapId = new long[1];
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("자리 제약")), owner);
            maps.save(m);
            mapId[0] = m.getId();
        });
        String sql = "INSERT INTO map_member (map_id, account_id, seat, joined_at) VALUES (?, ?, ?, CURRENT_TIMESTAMP)";
        db.update(sql, mapId[0], a.getId(), 1);
        assertThatThrownBy(() -> db.update(sql, mapId[0], b.getId(), 1)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update(sql, mapId[0], b.getId(), 3)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
