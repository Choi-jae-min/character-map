package com.example.charactermap.account;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 탈퇴 (정책 14장): 재인증, 소유 관계도·사진 즉시 삭제, 다른 관계도 참여 해제, 세션 끊김. */
class WithdrawTest extends ApiTest {
    @Autowired MemberRepository members;
    @Autowired com.example.charactermap.repository.SnapshotRepository snapshots;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate db;

    @Test
    void withdrawDeletesOwnedMapsAndLeavesOthers() throws Exception {
        Account me = member("leaver");
        Account friend = member("friend");
        long[] ids = new long[3];
        tx.executeWithoutResult(s -> {
            Work w = works.save(new Work("탈퇴 시험"));
            RelMap mine = new RelMap(w, me);
            mine.addSnapshot("처음", "");
            maps.save(mine);
            members.save(new MapMember(mine, friend, 1)); // 내 관계도에 친구가 참여
            RelMap theirs = new RelMap(w, friend);
            theirs.addSnapshot("처음", "");
            maps.save(theirs);
            members.save(new MapMember(theirs, me, 1)); // 친구 관계도에 내가 참여
            ids[0] = mine.getId();
            ids[1] = mine.getSnapshots().get(0).getId();
            ids[2] = theirs.getId();
        });
        new com.example.charactermap.support.Fill(tx, snapshots).photo(ids[1], "가", new byte[]{9, 9}, "image/png");
        MockHttpSession s = login(me);
        MockHttpSession other = login(me);

        mvc.perform(get("/api/account").session(s))
                .andExpect(jsonPath("$.ownedMaps").value(1))
                .andExpect(jsonPath("$.shared[0].members[0]").value(friend.getUsername()));

        mvc.perform(json(delete("/api/account"), "{\"password\":\"wrong-pass\"}").session(s).with(csrf()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("BAD_PASSWORD"));
        mvc.perform(json(delete("/api/account"), "{\"password\":\"password-123\"}").session(s).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(accounts.findById(me.getId())).isEmpty();
        assertThat(maps.findById(ids[0])).isEmpty();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM snapshot WHERE id = ?", Long.class, ids[1])).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM character_card WHERE snapshot_id = ?", Long.class, ids[1])).isZero();
        assertThat(maps.findById(ids[2])).isPresent(); // 친구 관계도는 남고
        assertThat(members.existsByMapIdAndAccountId(ids[2], me.getId())).isFalse(); // 내 참여만 풀린다
        assertThat(db.queryForObject("SELECT COUNT(*) FROM account_token WHERE account_id = ?", Long.class, me.getId())).isZero();
        // 다른 기기 세션도 끊긴다
        mvc.perform(get("/api/auth/me").session(other)).andExpect(jsonPath("$.user").value(nullValue()));
        // 친구는 더는 내 관계도를 볼 수 없다
        mvc.perform(get("/api/maps/" + ids[0]).session(login(friend))).andExpect(status().isNotFound());
    }
}
