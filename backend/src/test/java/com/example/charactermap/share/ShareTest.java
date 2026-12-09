package com.example.charactermap.share;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 초대·수락·멤버 제외·공개 범위·작품 페이지·신고로 내림 (정책 5·6·8·9·16장). */
class ShareTest extends ApiTest {
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate db;
    @Autowired com.example.charactermap.repository.SnapshotRepository snapshots;

    Account owner, friend, other;
    MockHttpSession ownerS, friendS, otherS;
    long mapId, snapId, workId;

    @BeforeEach
    void setUp() throws Exception {
        owner = member("owner");
        friend = member("friend");
        other = member("other");
        tx.executeWithoutResult(s -> {
            Work w = works.save(new Work("공유 시험"));
            RelMap m = new RelMap(w, owner);
            m.addSnapshot("1부", "").setEpisode(30);
            m.addSnapshot("2부", "").setEpisode(120);
            maps.save(m);
            mapId = m.getId();
            snapId = m.getSnapshots().get(0).getId();
            workId = w.getId();
        });
        ownerS = login(owner);
        friendS = login(friend);
        otherS = login(other);
    }

    private long invite(Account who) throws Exception {
        String r = body(mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"" + who.getEmail() + "\"}")
                .session(ownerS).with(csrf())).andExpect(status().isCreated()).andReturn());
        return Long.parseLong(r.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Test
    void inviteAcceptAndEdit() throws Exception {
        long id = invite(friend);
        // 초대 메일에 수락 링크
        assertThat(mailer.recent().get(0).text()).contains("/invites/" + id);
        // 받은 사람만 초대를 본다
        mvc.perform(get("/api/invites/" + id).session(otherS)).andExpect(status().isNotFound());
        mvc.perform(get("/api/invites").session(friendS)).andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].owner").value(owner.getUsername()));
        mvc.perform(get("/api/home").session(friendS)).andExpect(jsonPath("$.invites[0].id").value(id));
        // 수락 전에는 비공개 관계도를 못 본다
        mvc.perform(get("/api/maps/" + mapId).session(friendS)).andExpect(status().isNotFound());
        // 다른 사람이 수락할 수 없다
        mvc.perform(post("/api/invites/" + id + "/accept").session(otherS).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/api/invites/" + id + "/accept").session(friendS).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("accepted"));
        // 두 번 눌러도 한 번만
        mvc.perform(post("/api/invites/" + id + "/accept").session(friendS).with(csrf())).andExpect(status().isOk());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM map_member WHERE map_id = ?", Long.class, mapId)).isEqualTo(1);
        mvc.perform(get("/api/maps/" + mapId).session(friendS)).andExpect(jsonPath("$.role").value("editor"));
        mvc.perform(get("/api/home").session(friendS))
                .andExpect(jsonPath("$.joined[0].mapId").value(mapId))
                .andExpect(jsonPath("$.joined[0].owner").value(owner.getUsername()))
                .andExpect(jsonPath("$.invites", hasSize(0)));
        // 공동작업자는 초대·공개 범위·지우기를 못 한다
        mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"" + other.getEmail() + "\"}")
                .session(friendS).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"public\"}").session(friendS).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/maps/" + mapId).session(friendS).with(csrf())).andExpect(status().isForbidden());
        // 멤버 목록: 공동작업자에게는 대기 중인 초대가 안 보인다
        invite(other);
        mvc.perform(get("/api/maps/" + mapId + "/members").session(friendS))
                .andExpect(jsonPath("$.owner.username").value(owner.getUsername()))
                .andExpect(jsonPath("$.editors[0].username").value(friend.getUsername()))
                .andExpect(jsonPath("$.invites", hasSize(0))).andExpect(jsonPath("$.max").value(3));
        mvc.perform(get("/api/maps/" + mapId + "/members").session(ownerS)).andExpect(jsonPath("$.invites", hasSize(1)));
        mvc.perform(get("/api/maps/" + mapId + "/members").session(otherS)).andExpect(status().isNotFound());
    }

    @Test
    void inviteRules() throws Exception {
        // 회원이 아니면 알려 준다
        mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"nobody@example.com\"}").session(ownerS).with(csrf()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NO_MEMBER"));
        // 이메일 인증 전인 회원도 초대할 수 없다
        String unv = "unv_" + mapId;
        accounts.save(Account.signUp(unv, unv + "@example.com", "x", "v"));
        mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"" + unv.toUpperCase() + "@example.com\"}").session(ownerS).with(csrf()))
                .andExpect(status().isNotFound());
        // 나 자신
        mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"" + owner.getEmail() + "\"}").session(ownerS).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_MEMBER"));
        long id = invite(friend);
        // 대기 중인 초대가 있으면 다시 못 보낸다
        mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"" + friend.getEmail() + "\"}").session(ownerS).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_INVITED"));
        // 취소하면 수락할 수 없다
        mvc.perform(delete("/api/invites/" + id).session(friendS).with(csrf())).andExpect(status().isNotFound()); // 비멤버에게는 관계도가 없는 것처럼
        mvc.perform(delete("/api/invites/" + id).session(ownerS).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post("/api/invites/" + id + "/accept").session(friendS).with(csrf()))
                .andExpect(status().isGone()).andExpect(jsonPath("$.code").value("INVITE_CLOSED"));
        // 7일이 지나면 만료
        long late = invite(friend);
        db.update("UPDATE invite SET expires_at = ? WHERE id = ?", java.time.LocalDateTime.now().minusSeconds(1), late);
        mvc.perform(post("/api/invites/" + late + "/accept").session(friendS).with(csrf()))
                .andExpect(status().isGone()).andExpect(jsonPath("$.code").value("INVITE_EXPIRED"));
        mvc.perform(get("/api/invites").session(friendS)).andExpect(jsonPath("$", hasSize(0)));
        // 만료된 초대 뒤에는 새로 보낼 수 있고, 거절할 수 있다
        long again = invite(friend);
        mvc.perform(post("/api/invites/" + again + "/decline").session(friendS).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapId).session(friendS)).andExpect(status().isNotFound());
        // 비회원은 401
        mvc.perform(get("/api/invites")).andExpect(status().isUnauthorized());
    }

    @Test
    void capacityIsThreeAndRemovalCutsAccess() throws Exception {
        Account third = member("third");
        long a = invite(friend), b = invite(other), c = invite(third);
        mvc.perform(post("/api/invites/" + a + "/accept").session(friendS).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/invites/" + b + "/accept").session(otherS).with(csrf())).andExpect(status().isOk());
        MockHttpSession thirdS = login(third);
        mvc.perform(post("/api/invites/" + c + "/accept").session(thirdS).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FULL"))
                .andExpect(jsonPath("$.detail").value(containsString("정원이 찼어요")));
        // 꽉 차면 새 초대도 막는다
        mvc.perform(json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"boss@example.com\"}").session(ownerS).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FULL"));
        // 공동작업자는 다른 사람을 내보낼 수 없고 스스로 나갈 수 있다
        mvc.perform(delete("/api/maps/" + mapId + "/members/" + other.getId()).session(friendS).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/maps/" + mapId + "/members/" + friend.getId()).session(friendS).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapId).session(friendS)).andExpect(status().isNotFound());
        // 작성자가 내보내면 바로 못 본다 (사진도)
        mvc.perform(delete("/api/maps/" + mapId + "/members/" + other.getId()).session(ownerS).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapId).session(otherS)).andExpect(status().isNotFound());
        // 자리가 비면 다시 들어올 수 있다 (예전에 수락한 초대로는 안 된다)
        mvc.perform(post("/api/invites/" + a + "/accept").session(friendS).with(csrf())).andExpect(status().isGone());
        mvc.perform(post("/api/invites/" + c + "/accept").session(thirdS).with(csrf())).andExpect(status().isOk());
    }

    @Test
    void publicMapOnWorkPageShowsOnlySnapshotNames() throws Exception {
        new com.example.charactermap.support.Fill(tx, snapshots).photo(snapId, "가", new byte[]{1, 2}, "image/png");
        mvc.perform(get("/api/works/" + workId + "/maps")).andExpect(jsonPath("$.maps", hasSize(0)));
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"public\"}").session(ownerS).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.visibility").value("public"));
        String page = body(mvc.perform(get("/api/works/" + workId + "/maps")).andExpect(status().isOk())
                .andExpect(jsonPath("$.work.title").value("공유 시험"))
                .andExpect(jsonPath("$.maps[0].episode").value(120))
                .andExpect(jsonPath("$.maps[0].snapshots[*].name", contains("1부", "2부"))).andReturn());
        assertThat(page).doesNotContain("affiliations").doesNotContain("relations").doesNotContain(owner.getUsername());
        mvc.perform(get("/api/works").param("q", "공유 시험"))
                .andExpect(jsonPath("$[?(@.id == " + workId + ")].mapCount", contains(1)));
        // 확인 창용 brief: 비회원도, 내용 없이
        String brief = body(mvc.perform(get("/api/maps/" + mapId + "/brief")).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("viewer")).andExpect(jsonPath("$.snapshots[1].episode").value(120)).andReturn());
        assertThat(brief).doesNotContain("affiliations");
        mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", containsString("public")));
        // 비공개로 돌리면 바로 빠진다 (사진 포함)
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"private\"}").session(ownerS).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/works/" + workId + "/maps")).andExpect(jsonPath("$.maps", hasSize(0)));
        mvc.perform(get("/api/maps/" + mapId + "/brief")).andExpect(status().isNotFound());
        mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가")).andExpect(status().isNotFound());
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"link\"}").session(ownerS).with(csrf())).andExpect(status().isBadRequest());
    }

    @Test
    void episodeOrderPutsUnknownLast() throws Exception {
        long[] ids = new long[2];
        tx.executeWithoutResult(s -> {
            Work w = works.getReferenceById(workId);
            RelMap none = new RelMap(w, other);
            none.addSnapshot("처음", "");
            none.setVisibility(com.example.charactermap.domain.Visibility.PUBLIC);
            RelMap early = new RelMap(w, friend);
            early.addSnapshot("처음", "").setEpisode(5);
            early.setVisibility(com.example.charactermap.domain.Visibility.PUBLIC);
            ids[0] = maps.save(none).getId();
            ids[1] = maps.save(early).getId();
        });
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"public\"}").session(ownerS).with(csrf()));
        mvc.perform(get("/api/works/" + workId + "/maps"))
                .andExpect(jsonPath("$.maps[*].mapId", contains((int) ids[1], (int) mapId, (int) ids[0])));
    }

    @Test
    void adminHideAndUnhide() throws Exception {
        MockHttpSession boss = login("boss", "admin-pass-1234");
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"public\"}").session(ownerS).with(csrf()));
        // 운영자만
        mvc.perform(json(post("/api/admin/maps/" + mapId + "/hide"), "{\"reason\":\"x\"}").session(ownerS).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/admin/maps/" + mapId + "/hide"), "{\"reason\":\"저작권 신고\"}").session(boss).with(csrf()))
                .andExpect(status().isNoContent());
        // 비공개처럼: 비회원·비멤버는 못 보고 작품 페이지에서 빠진다
        mvc.perform(get("/api/maps/" + mapId)).andExpect(status().isNotFound());
        mvc.perform(get("/api/maps/" + mapId).session(otherS)).andExpect(status().isNotFound());
        mvc.perform(get("/api/works/" + workId + "/maps")).andExpect(jsonPath("$.maps", hasSize(0)));
        // 작성자는 사유를 보고 계속 고칠 수 있지만 다시 공개할 수 없다
        mvc.perform(get("/api/maps/" + mapId).session(ownerS)).andExpect(jsonPath("$.hidden").value("저작권 신고"));
        mvc.perform(json(patch("/api/maps/" + mapId), "{\"visibility\":\"public\"}").session(ownerS).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HIDDEN"));
        mvc.perform(json(post("/api/maps/" + mapId + "/ops"), "{\"clientOpId\":\"h1\",\"type\":\"snapshot.update\",\"id\":" + snapId + ",\"rev\":1,\"name\":\"1부 끝\"}")
                .session(ownerS).with(csrf())).andExpect(status().isOk());
        assertThat(mailer.recent().get(0).to()).isEqualTo(owner.getEmail());
        assertThat(mailer.recent().get(0).text()).contains("저작권 신고");
        // 풀면 비공개로 돌아간다
        mvc.perform(post("/api/admin/maps/" + mapId + "/unhide").session(boss).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapId).session(ownerS))
                .andExpect(jsonPath("$.visibility").value("private")).andExpect(jsonPath("$.hidden").value(nullValue()));
        mvc.perform(get("/api/admin/maps/" + mapId + "/log").session(boss))
                .andExpect(jsonPath("$[*].action", contains("hide", "unhide")));
    }

    @Test
    void ownerDeletesMap() throws Exception {
        long id = invite(friend);
        mvc.perform(post("/api/invites/" + id + "/accept").session(friendS).with(csrf()));
        mvc.perform(delete("/api/maps/" + mapId).session(ownerS).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapId).session(ownerS)).andExpect(status().isNotFound());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM map_member WHERE map_id = ?", Long.class, mapId)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM invite WHERE map_id = ?", Long.class, mapId)).isZero();
    }
}
