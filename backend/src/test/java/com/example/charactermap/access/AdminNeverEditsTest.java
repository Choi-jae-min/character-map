package com.example.charactermap.access;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Invite;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.InviteRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.support.ApiTest;
import com.example.charactermap.support.Fill;
import com.example.charactermap.repository.SnapshotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 운영자 계정은 어떤 경우에도 내용을 고치지 않는다 (2026-12-10 결정).
 * 운영자가 그 관계도의 작성자이거나 공동작업자여도 역할은 admin이고, 고치는 길은 모두 403이다.
 * 작품·관계도 만들기, 공동작업자로 초대 받기·수락도 막는다. 실시간 연결은 live/SocketTest가 본다.
 */
class AdminNeverEditsTest extends ApiTest {
    enum Seat { OWNER, MEMBER }

    static final AtomicInteger OPS = new AtomicInteger();

    @Autowired MemberRepository members;
    @Autowired InviteRepository invites;
    @Autowired SnapshotRepository snapshots;
    @Autowired TransactionTemplate tx;

    Account admin, other;
    MockHttpSession session;

    @BeforeEach
    void setUp() throws Exception {
        admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        other = member("other");
        session = loginAdmin();
    }

    /** 운영자가 작성자(OWNER)이거나 공동작업자(MEMBER)인 관계도 하나. */
    private long[] mapWithAdmin(Seat seat) {
        long[] ids = new long[2];
        tx.executeWithoutResult(s -> {
            Account owner = seat == Seat.OWNER ? admin : other;
            RelMap m = new RelMap(works.save(new Work("운영자 자리 " + seat)), owner);
            m.addSnapshot("처음", "");
            m.setVisibility(Visibility.PRIVATE);
            maps.save(m);
            if (seat == Seat.MEMBER) members.save(new MapMember(m, admin, 1));
            ids[0] = m.getId();
            ids[1] = m.getSnapshots().get(0).getId();
        });
        return ids;
    }

    @ParameterizedTest
    @EnumSource(Seat.class)
    void adminSeatGivesNoEditRights(Seat seat) throws Exception {
        long[] ids = mapWithAdmin(seat);
        long mapId = ids[0], snapId = ids[1];
        new Fill(tx, snapshots).photo(snapId, "가", new byte[]{1, 2, 3}, "image/jpeg");

        // 읽기는 된다 (역할은 admin)
        mvc.perform(get("/api/maps/" + mapId).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("admin"));
        // 고치기는 모두 403
        mvc.perform(json(post("/api/maps/" + mapId + "/ops"), "{\"clientOpId\":\"a" + OPS.incrementAndGet()
                + "\",\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"나\"}").session(session).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/snapshots/" + snapId + "/photo").param("name", "다").content(new byte[]{9})
                .contentType("image/png").session(session).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/snapshots/" + snapId + "/photo").param("name", "가").session(session).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/maps/" + mapId + "/ops").param("after", "0").session(session)).andExpect(status().isForbidden());
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"public\"}").session(session).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"" + other.getEmail() + "\"}")
                .session(session).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/maps/" + mapId).session(session).with(csrf())).andExpect(status().isForbidden());
        // 공동작업자 자리에서 스스로 빠지기도 고치기 권한이 필요해서 403 (자리는 작성자가 정리한다)
        mvc.perform(delete("/api/maps/" + mapId + "/members/" + admin.getId()).session(session).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotCreateWorksOrMaps() throws Exception {
        mvc.perform(json(post("/api/works"), "{\"title\":\"운영자 작품\"}").session(session).with(csrf()))
                .andExpect(status().isForbidden());
        long workId = tx.execute(s -> works.save(new Work("남의 작품")).getId());
        mvc.perform(json(post("/api/maps"), "{\"workId\":" + workId + "}").session(session).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotBeInvitedOrAccept() throws Exception {
        long[] ids = new long[2];
        Account owner = member("inviter");
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("초대 시험")), owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            ids[0] = m.getId();
            // 예전에 만들어진 초대가 남아 있는 경우
            ids[1] = invites.save(new Invite(m, admin)).getId();
        });
        if (admin.getEmail() != null) {
            mvc.perform(json(post("/api/maps/" + ids[0] + "/invites"), "{\"email\":\"" + admin.getEmail() + "\"}")
                    .session(login(owner)).with(csrf())).andExpect(status().isForbidden());
        }
        mvc.perform(post("/api/invites/" + ids[1] + "/accept").session(session).with(csrf())).andExpect(status().isForbidden());
        org.assertj.core.api.Assertions.assertThat(members.existsByMapIdAndAccountId(ids[0], admin.getId())).isFalse();
    }
}
