package com.example.charactermap.admin;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Invite;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.InviteRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.support.ApiTest;
import com.example.charactermap.support.Fill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 운영자 강제 삭제와 그 기록 (정책 16장, 2026-12-10 결정).
 * - 운영자만, 사유 분류(photo·name·copyright)와 사유 글이 있어야 지운다.
 * - 기록(admin_removal)은 지운 뒤에도 남고, API로 쓰거나 고칠 수 없고, DB도 고치기·지우기를 막는다.
 * - 기록에는 사진 바이트나 이름 같은 내용이 없다.
 */
class AdminRemovalTest extends ApiTest {
    @Autowired MemberRepository members;
    @Autowired InviteRepository invites;
    @Autowired SnapshotRepository snapshots;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate db;

    Account owner, editor, invitee;
    long mapId, snap1, snap2, workId;
    MockHttpSession boss, ownerS;

    @BeforeEach
    void setUp() throws Exception {
        owner = member("owner");
        editor = member("editor");
        invitee = member("invitee");
        tx.executeWithoutResult(s -> {
            Work w = works.save(new Work("삭제 시험"));
            RelMap m = new RelMap(w, owner);
            m.setVisibility(Visibility.PUBLIC);
            m.addSnapshot("1부", "");
            m.addSnapshot("2부", "");
            maps.save(m);
            members.save(new MapMember(m, editor, 1));
            invites.save(new Invite(m, invitee));
            mapId = m.getId();
            workId = w.getId();
            snap1 = m.getSnapshots().get(0).getId();
            snap2 = m.getSnapshots().get(1).getId();
        });
        Fill fill = new Fill(tx, snapshots);
        fill.relation(snap1, "가", "나", "친구");
        fill.photo(snap1, "가", new byte[]{1, 2, 3}, "image/jpeg");
        fill.photo(snap2, "가", new byte[]{1, 2, 3}, "image/jpeg");
        boss = loginAdmin();
        ownerS = login(owner);
    }

    private long card(long snapId, String name) {
        return db.queryForObject("SELECT id FROM character_card WHERE snapshot_id = ? AND name = ?", Long.class, snapId, name);
    }

    private String removal(String category, String reason) {
        return "{\"category\":" + (category == null ? "null" : "\"" + category + "\"") + ",\"reason\":"
                + (reason == null ? "null" : "\"" + reason + "\"") + "}";
    }

    @Test
    void onlyAdminWithCategoryAndReason() throws Exception {
        String url = "/api/admin/maps/" + mapId;
        mvc.perform(json(delete(url), removal("copyright", "권리자 신고")).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(json(delete(url), removal("copyright", "권리자 신고")).session(ownerS).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(json(delete(url), removal("copyright", "권리자 신고")).session(boss)).andExpect(status().isForbidden()); // CSRF
        mvc.perform(delete(url).session(boss).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(json(delete(url), removal("copyright", "  ")).session(boss).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(json(delete(url), removal("spam", "광고")).session(boss).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(json(delete(url), removal(null, "사유")).session(boss).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(json(delete(url), removal("copyright", "x".repeat(501))).session(boss).with(csrf())).andExpect(status().isBadRequest());
        assertThat(maps.existsById(mapId)).isTrue();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM admin_removal WHERE map_id = ?", Long.class, mapId)).isZero();
    }

    @Test
    void removeMapDeletesEverythingAndKeepsLog() throws Exception {
        mvc.perform(json(delete("/api/admin/maps/" + mapId), removal("copyright", "권리자 신고 #12")).session(boss).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapId).session(ownerS)).andExpect(status().isNotFound());
        mvc.perform(get("/api/maps/" + mapId).session(boss)).andExpect(status().isNotFound());
        for (String t : List.of("map_member", "invite", "map_op", "snapshot", "affiliation")) {
            assertThat(db.queryForObject("SELECT COUNT(*) FROM " + t + " WHERE map_id = ?", Long.class, mapId)).as(t).isZero();
        }
        assertThat(db.queryForObject("SELECT COUNT(*) FROM character_card WHERE snapshot_id IN (?, ?)", Long.class, snap1, snap2)).isZero();

        Map<String, Object> row = db.queryForMap("SELECT * FROM admin_removal WHERE map_id = ?", mapId);
        Account admin = accounts.findByUsername("boss").orElseThrow();
        assertThat(row.get("ACTOR_ID") != null ? row.get("ACTOR_ID") : row.get("actor_id")).isEqualTo(admin.getId());
        mvc.perform(get("/api/admin/removals").param("mapId", String.valueOf(mapId)).session(boss))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].actor").value("boss"))
                .andExpect(jsonPath("$[0].target").value("map"))
                .andExpect(jsonPath("$[0].workId").value(workId))
                .andExpect(jsonPath("$[0].category").value("copyright"))
                .andExpect(jsonPath("$[0].reason").value("권리자 신고 #12"))
                .andExpect(jsonPath("$[0].scope").value(containsString("시점 2개")))
                .andExpect(jsonPath("$[0].scope").value(containsString("사진 2장")))
                .andExpect(jsonPath("$[0].at").exists());
        // 작성자에게 알린다
        assertThat(mailer.recent().get(0).to()).isEqualTo(owner.getEmail());
        assertThat(mailer.recent().get(0).text()).contains("저작권", "권리자 신고 #12");
    }

    /** 기록 칸은 가리키는 번호와 사유뿐: 사진 바이트·이름·관계 같은 내용 칸이 없다. */
    @Test
    void logKeepsNoContent() {
        List<String> cols = db.queryForList(
                "SELECT LOWER(column_name) FROM information_schema.columns WHERE LOWER(table_name) = 'admin_removal'", String.class);
        assertThat(cols).containsExactlyInAnyOrder("id", "actor_id", "actor_username", "target", "work_id", "map_id",
                "snapshot_id", "card_id", "category", "reason", "scope", "created_at"); // scope는 수와 번호만 (V7)
        // 외래 키가 없어서 지운 대상이 사라져도 같이 지워지지 않는다
        assertThat(db.queryForObject("SELECT COUNT(*) FROM information_schema.table_constraints"
                + " WHERE LOWER(table_name) = 'admin_removal' AND constraint_type = 'FOREIGN KEY'", Long.class)).isZero();
    }

    @Test
    void logIsAppendOnlyInDb() throws Exception {
        mvc.perform(json(delete("/api/admin/maps/" + mapId), removal("name", "욕설 이름")).session(boss).with(csrf()))
                .andExpect(status().isNoContent());
        assertThatThrownBy(() -> db.update("UPDATE admin_removal SET reason = '바꿈' WHERE map_id = ?", mapId))
                .hasStackTraceContaining("append-only");
        assertThatThrownBy(() -> db.update("DELETE FROM admin_removal WHERE map_id = ?", mapId))
                .hasStackTraceContaining("append-only");
        assertThat(db.queryForObject("SELECT reason FROM admin_removal WHERE map_id = ?", String.class, mapId)).isEqualTo("욕설 이름");
    }

    /** 기록을 쓰거나 고치는 API는 없다 (운영자도). */
    @Test
    void noApiWritesTheLog() throws Exception {
        for (var b : List.of(post("/api/admin/removals"), put("/api/admin/removals"), patch("/api/admin/removals"),
                delete("/api/admin/removals"))) {
            mvc.perform(json(b, "{\"reason\":\"x\"}").session(boss).with(csrf())).andExpect(status().isMethodNotAllowed());
        }
        mvc.perform(get("/api/admin/removals").session(ownerS)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/removals")).andExpect(status().isUnauthorized());
    }

    /** 요청한 카드의 사진 하나만 지운다. 다른 시점의 같은 이름 카드 사진은 그대로 (2026-12-10 결정). */
    @Test
    void removePhotoOnlyTheIdentifiedCard() throws Exception {
        long c1 = card(snap1, "가"), c2 = card(snap2, "가");
        mvc.perform(json(delete("/api/admin/cards/" + c1 + "/photo"), removal("name", "x")).session(boss).with(csrf()))
                .andExpect(status().isBadRequest()); // 사진은 photo·copyright 사유로만
        mvc.perform(json(delete("/api/admin/cards/" + c1 + "/photo"), removal("photo", "부적절한 사진")).session(ownerS).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(json(delete("/api/admin/cards/" + c1 + "/photo"), removal("photo", "부적절한 사진")).session(boss).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.removed").value(1))
                .andExpect(jsonPath("$.cardIds", contains((int) c1)));
        // 지운 카드만 사진이 없고, 다른 시점의 같은 이름 카드는 사진이 남는다
        mvc.perform(get("/api/snapshots/" + snap1 + "/photo").param("name", "가").session(ownerS)).andExpect(status().isNotFound());
        mvc.perform(get("/api/snapshots/" + snap2 + "/photo").param("name", "가").session(ownerS)).andExpect(status().isOk());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM character_card WHERE id = ? AND (photo IS NOT NULL OR photo_type IS NOT NULL)",
                Long.class, c1)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM character_card WHERE id = ? AND photo_type IS NOT NULL",
                Long.class, c2)).isEqualTo(1);
        // 인물·관계는 그대로
        mvc.perform(get("/api/snapshots/" + snap1).session(ownerS)).andExpect(jsonPath("$.relations", hasSize(1)));
        // 멤버 화면이 따라오게 photo.delete 연산 하나로 남는다
        assertThat(db.queryForList("SELECT kind FROM map_op WHERE map_id = ?", String.class, mapId)).containsExactly("photo.delete");
        // 기록: 실제로 지운 카드 번호 하나와 범위
        var rows = db.queryForList("SELECT card_id, snapshot_id, scope FROM admin_removal WHERE map_id = ? AND target = 'PHOTO'", mapId);
        assertThat(rows).hasSize(1);
        assertThat(((Number) rows.get(0).get("CARD_ID")).longValue()).isEqualTo(c1);
        assertThat(((Number) rows.get(0).get("SNAPSHOT_ID")).longValue()).isEqualTo(snap1);
        assertThat((String) rows.get(0).get("SCOPE")).contains("사진 1장", "카드 " + c1, "시점 " + snap1).doesNotContain("가");
        mvc.perform(get("/api/admin/removals").param("mapId", String.valueOf(mapId)).session(boss))
                .andExpect(jsonPath("$[0].cardId").value(c1)).andExpect(jsonPath("$[0].scope").value(containsString("카드 " + c1)));
        // 다시 지우면 지울 사진이 없다 (기록도 더 남지 않음)
        mvc.perform(json(delete("/api/admin/cards/" + c1 + "/photo"), removal("photo", "또")).session(boss).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM admin_removal WHERE map_id = ? AND target = 'PHOTO'", Long.class, mapId)).isEqualTo(1);
        // 다른 시점 사진은 그 카드 번호로 따로 지워야 한다
        mvc.perform(json(delete("/api/admin/cards/" + c2 + "/photo"), removal("copyright", "저작권 사진")).session(boss).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cardIds", contains((int) c2)));
    }

    @Test
    void removeWorkOnlyAfterItsMaps() throws Exception {
        mvc.perform(json(delete("/api/admin/works/" + workId), removal("photo", "x")).session(boss).with(csrf()))
                .andExpect(status().isBadRequest()); // 작품은 name·copyright만
        mvc.perform(json(delete("/api/admin/works/" + workId), removal("name", "부적절한 작품 이름")).session(boss).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("WORK_HAS_MAPS"));
        mvc.perform(json(delete("/api/admin/maps/" + mapId), removal("name", "부적절한 작품 이름")).session(boss).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(json(delete("/api/admin/works/" + workId), removal("name", "부적절한 작품 이름")).session(boss).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/works/" + workId)).andExpect(status().isNotFound());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM admin_removal WHERE work_id = ?", Long.class, workId)).isEqualTo(2);
    }
}
