package com.example.charactermap.deploy;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Invite;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.InviteRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.support.ApiTest;
import com.example.charactermap.support.Fill;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * deploy/tools/dev-remove-maps*.sql을 Postgres 16에서 그대로 돌려 본다 (dev 관계도 모두 지우기, 2026-12-10 승인).
 * - 미리보기 숫자가 실제 줄 수와 맞고, 지우기는 고른 번호의 관계도와 딸린 줄을 빠짐없이 지운다.
 * - 계정·운영자 기록(admin_log, admin_removal)은 남고, 고르지 않은(뒤에 생긴) 관계도는 건드리지 않는다.
 * - map·snapshot·character_card·work를 가리키는 표가 새로 생기면 SQL 파일에 없다는 걸로 실패한다.
 * 예시 데이터는 끄고 시작한다 (dev와 같게). Docker가 없으면 건너뛴다.
 */
@Testcontainers(disabledWithoutDocker = true)
class DevRemoveMapsSqlTest extends ApiTest {
    @Container
    static PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
        r.add("app.sample-data", () -> "false");
    }

    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired MemberRepository members;
    @Autowired InviteRepository invites;
    @Autowired SnapshotRepository snapshots;

    private static String sql(String file, String ids, String workIds) throws Exception {
        return Files.readString(Path.of("../deploy/tools/" + file))
                .replace(":work_ids", workIds.isEmpty() ? "-1" : workIds)
                .replace(":ids", ids.isEmpty() ? "-1" : ids);
    }

    private String list(String q) {
        return db.queryForObject("SELECT COALESCE(string_agg(id::text, ',' ORDER BY id), '') FROM " + q, String.class);
    }

    private long count(String q, Object... args) {
        return db.queryForObject("SELECT COUNT(*) FROM " + q, Long.class, args);
    }

    /** 관계도 하나에 딸린 것을 골고루: 시점 2개, 관계, 인물(사진·소속), 소속, 공동작업자, 초대, 연산 기록. */
    private long fullMap(Account owner, Account editor, Account invitee) throws Exception {
        long[] ids = new long[2];
        tx.executeWithoutResult(s -> {
            Work w = works.save(new Work("지울 작품"));
            RelMap m = new RelMap(w, owner);
            m.addSnapshot("1부", "");
            maps.save(m);
            members.save(new MapMember(m, editor, 1));
            invites.save(new Invite(m, invitee));
            ids[0] = m.getId();
            ids[1] = m.getSnapshots().get(0).getId();
        });
        MockHttpSession s = login(owner);
        String base = "/api/maps/" + ids[0] + "/ops";
        mvc.perform(json(post(base), "{\"clientOpId\":\"a" + ids[0] + "\",\"type\":\"affiliation.add\",\"name\":\"가문\"}")
                .session(s).with(csrf())).andExpect(status().isOk());
        long aff = db.queryForObject("SELECT id FROM affiliation WHERE map_id = ?", Long.class, ids[0]);
        mvc.perform(json(post(base), "{\"clientOpId\":\"r" + ids[0] + "\",\"type\":\"relation.add\",\"snapshotId\":" + ids[1]
                + ",\"a\":\"가\",\"b\":\"나\",\"label\":\"친구\"}").session(s).with(csrf())).andExpect(status().isOk());
        long card = db.queryForObject("SELECT id FROM character_card WHERE snapshot_id = ? AND name = '가'", Long.class, ids[1]);
        mvc.perform(json(post(base), "{\"clientOpId\":\"c" + ids[0] + "\",\"type\":\"card.update\",\"id\":" + card
                + ",\"rev\":1,\"affiliations\":[" + aff + "]}").session(s).with(csrf())).andExpect(status().isOk());
        mvc.perform(json(post(base), "{\"clientOpId\":\"s" + ids[0] + "\",\"type\":\"snapshot.add\",\"name\":\"2부\",\"copyFrom\":"
                + ids[1] + "}").session(s).with(csrf())).andExpect(status().isOk());
        new Fill(tx, snapshots).photo(ids[1], "가", new byte[]{1, 2, 3}, "image/jpeg");
        return ids[0];
    }

    @Test
    void previewMatchesAndRunRemovesOnlyPreviewedRows() throws Exception {
        Account owner = member("owner"), editor = member("editor"), invitee = member("invitee");
        long m1 = fullMap(owner, editor, invitee), m2 = fullMap(editor, owner, invitee);
        works.save(new Work("관계도 없는 작품"));
        // 운영자 기록 (남아야 함)
        mvc.perform(json(delete("/api/admin/maps/" + m2), "{\"category\":\"name\",\"reason\":\"시험\"}").session(loginAdmin()).with(csrf()))
                .andExpect(status().isNoContent());
        db.update("INSERT INTO admin_log (admin_id, map_id, action, reason, created_at) VALUES (NULL, ?, 'HIDE', '예전', now())", m1);
        long m3 = fullMap(owner, editor, invitee);

        String ids = list("map"), workIds = list("work");
        assertThat(ids).isEqualTo(m1 + "," + m3);
        long accounts = count("account"), removals = count("admin_removal"), adminLogs = count("admin_log");

        // 미리보기: 아무것도 바꾸지 않고 표마다 숫자
        Map<String, Long> preview = new HashMap<>();
        db.query(sql("dev-remove-maps-count.sql", ids, workIds), rs -> { preview.put(rs.getString(1), rs.getLong(2)); });
        assertThat(preview).containsEntry("map", 2L).containsEntry("map_member", 2L).containsEntry("invite", 2L)
                .containsEntry("snapshot", 4L).containsEntry("character_card(photo)", 2L)
                .containsEntry("keep:account", accounts).containsEntry("keep:admin_removal", removals);
        assertThat(preview.get("card_affiliation")).isPositive();
        assertThat(preview.get("relation_line")).isPositive();
        assertThat(preview.get("map_op")).isPositive();
        assertThat(preview.get("work")).isEqualTo(count("work"));
        assertThat(list("map")).isEqualTo(ids);

        // 미리보기 뒤에 생긴 관계도는 건드리지 않는다
        long late = fullMap(invitee, owner, editor);
        long lateWork = db.queryForObject("SELECT work_id FROM map WHERE id = ?", Long.class, late);

        // 한 트랜잭션으로 (스크립트는 psql -1)
        String run = sql("dev-remove-maps.sql", ids, workIds);
        tx.executeWithoutResult(t -> { for (String st : statements(run)) db.update(st); });

        for (long m : new long[]{m1, m3}) {
            for (String t : List.of("map_member", "invite", "map_op", "snapshot", "affiliation")) {
                assertThat(count(t + " WHERE map_id = ?", m)).as(t).isZero();
            }
            assertThat(count("map WHERE id = ?", m)).isZero();
        }
        assertThat(count("character_card c WHERE NOT EXISTS (SELECT 1 FROM snapshot s WHERE s.id = c.snapshot_id)")).isZero();
        assertThat(count("card_affiliation ca WHERE NOT EXISTS (SELECT 1 FROM character_card c WHERE c.id = ca.card_id)")).isZero();
        assertThat(count("relation_line r WHERE NOT EXISTS (SELECT 1 FROM snapshot s WHERE s.id = r.snapshot_id)")).isZero();
        assertThat(list("map")).isEqualTo(String.valueOf(late));
        assertThat(list("work")).isEqualTo(String.valueOf(lateWork));
        assertThat(count("account")).isEqualTo(accounts);
        assertThat(count("admin_removal")).isEqualTo(removals);
        assertThat(count("admin_log")).isEqualTo(adminLogs);
    }

    /** 관계도 쪽 표를 가리키는 외래 키가 있는 표는 모두 SQL 파일이 다룬다 (새 표를 빠뜨리지 않게). */
    @Test
    void everyDependentTableIsCovered() throws Exception {
        String file = Files.readString(Path.of("../deploy/tools/dev-remove-maps.sql"));
        List<String> dependents = db.queryForList("""
                SELECT DISTINCT tc.table_name FROM information_schema.table_constraints tc
                JOIN information_schema.constraint_column_usage cu ON cu.constraint_name = tc.constraint_name
                WHERE tc.constraint_type = 'FOREIGN KEY' AND cu.table_name IN ('map', 'snapshot', 'character_card', 'work')
                """, String.class);
        assertThat(dependents).isNotEmpty();
        for (String t : dependents) assertThat(file).as(t).contains("DELETE FROM " + t + " ");
    }

    private static List<String> statements(String sql) {
        String noComments = sql.lines().filter(l -> !l.strip().startsWith("--")).reduce("", (a, b) -> a + "\n" + b);
        return java.util.Arrays.stream(noComments.split(";")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }
}
