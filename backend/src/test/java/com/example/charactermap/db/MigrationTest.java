package com.example.charactermap.db;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 표 이전 시험 (정책 4장). Flyway 전 ddl-auto가 만든 표(V1)에 예전 데이터를 넣고 V2 이후를 돌린다.
 * - 작품마다 관계도가 하나씩 생기고 map.id = work.id (예전 /maps/{id} 주소가 그대로 열린다)
 * - 시점·소속이 관계도로 옮겨 가고, 새 관계도 번호는 가장 큰 id 다음부터
 * H2는 늘, Postgres는 Docker가 있을 때만 돌린다.
 */
@Testcontainers(disabledWithoutDocker = true)
class MigrationTest {
    @Container
    static PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");

    /** 같은 컨테이너를 쓰는 시험끼리 섞이지 않게 빈 스키마에서 시작한다. */
    private static DataSource fresh() {
        DataSource ds = new DriverManagerDataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
        JdbcTemplate db = new JdbcTemplate(ds);
        db.execute("DROP SCHEMA public CASCADE");
        db.execute("CREATE SCHEMA public");
        return ds;
    }

    @Test
    void postgresLegacyDataMovesToMaps() {
        check(fresh(), "postgresql");
    }

    static void check(DataSource ds, String vendor) {
        Flyway v1 = Flyway.configure().dataSource(ds).locations("classpath:db/migration/" + vendor).target("1").load();
        v1.migrate();
        JdbcTemplate db = new JdbcTemplate(ds);
        // 예전 데이터: 작품 2개(id 3, 7), 시점 3개, 소속 1개. id를 일부러 띄엄띄엄 둔다.
        db.update("INSERT INTO work (id, title, genre, created_at) VALUES (3, '검은 탑', '판타지', TIMESTAMP '2026-12-01 10:00:00')");
        db.update("INSERT INTO work (id, title, created_at) VALUES (7, '달빛 정원', TIMESTAMP '2026-12-02 10:00:00')");
        db.update("INSERT INTO snapshot (id, work_id, name, sort_order, relations_text, updated_at) VALUES (11, 3, '1부 끝', 0, '', TIMESTAMP '2026-12-05 10:00:00')");
        db.update("INSERT INTO snapshot (id, work_id, name, sort_order, relations_text) VALUES (12, 7, '처음', 0, '')");
        db.update("INSERT INTO snapshot (id, work_id, name, sort_order, relations_text) VALUES (13, 7, '2부', 1, '')");
        db.update("INSERT INTO affiliation (id, work_id, name) VALUES (21, 7, '왕실')");
        db.update("INSERT INTO relation_line (id, snapshot_id, sort_order, from_name, to_name, kind, label, starred, status) VALUES (31, 12, 0, '아린', '도겸', 'both', '계약 연인', true, 'open')");

        Flyway.configure().dataSource(ds).locations("classpath:db/migration/" + vendor).load().migrate();

        List<Map<String, Object>> maps = db.queryForList("SELECT id, work_id, owner_id, visibility, version FROM map ORDER BY id");
        assertThat(maps).extracting(m -> ((Number) m.get("id")).longValue()).containsExactly(3L, 7L);
        assertThat(maps).allSatisfy(m -> {
            assertThat(((Number) m.get("work_id")).longValue()).isEqualTo(((Number) m.get("id")).longValue());
            assertThat(((Number) m.get("owner_id")).longValue()).isEqualTo(1L);
            assertThat(m.get("visibility")).isEqualTo("PRIVATE");
        });
        assertThat(db.queryForList("SELECT map_id FROM snapshot ORDER BY id", Long.class)).containsExactly(3L, 7L, 7L);
        assertThat(db.queryForObject("SELECT map_id FROM affiliation WHERE id = 21", Long.class)).isEqualTo(7L);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM relation_line", Long.class)).isEqualTo(1L);
        assertThat(db.queryForObject("SELECT role FROM account WHERE id = 1", String.class)).isEqualTo("ADMIN");
        // 고친 때: 시점의 가장 늦은 고친 때, 없으면 작품 만든 때
        assertThat(db.queryForObject("SELECT updated_at FROM map WHERE id = 3", java.sql.Timestamp.class).toString()).startsWith("2026-12-05");
        assertThat(db.queryForObject("SELECT updated_at FROM map WHERE id = 7", java.sql.Timestamp.class).toString()).startsWith("2026-12-02");

        // 새 관계도·계정 번호는 겹치지 않고 다음부터
        db.update("INSERT INTO map (work_id, owner_id, visibility, created_at, updated_at, version) VALUES (3, 1, 'PRIVATE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)");
        assertThat(db.queryForObject("SELECT MAX(id) FROM map", Long.class)).isEqualTo(8L);
        db.update("INSERT INTO account (username, role, created_at) VALUES ('reader', 'USER', CURRENT_TIMESTAMP)");
        assertThat(db.queryForObject("SELECT id FROM account WHERE username = 'reader'", Long.class)).isEqualTo(2L);
    }

    @Test
    void postgresSharedWorksAreSplitByMapOwner() {
        splitShared(fresh(), "postgresql");
    }

    /**
     * V8: 예전에 여러 회원의 관계도가 같이 가리키던 작품을 관계도 작성자마다 나눈다.
     * 가장 먼저 만든 관계도의 작성자가 원래 작품의 주인, 다른 작성자는 같은 이름·장르의 새 작품으로 옮긴다.
     * 관계도가 없던 작품은 주인이 비어 있다 (아무도 못 고침). 관계도·시점·숨김은 그대로.
     * 이어서 V9: 같은 작성자의 관계도 여럿도 관계도마다 작품을 나눈다 (가장 먼저 만든 관계도만 원래 작품).
     */
    static void splitShared(DataSource ds, String vendor) {
        Flyway.configure().dataSource(ds).locations("classpath:db/migration/" + vendor).target("7").load().migrate();
        JdbcTemplate db = new JdbcTemplate(ds);
        db.update("INSERT INTO account (id, username, role, created_at) VALUES (51, 'alice', 'USER', CURRENT_TIMESTAMP)");
        db.update("INSERT INTO account (id, username, role, created_at) VALUES (52, 'bob', 'USER', CURRENT_TIMESTAMP)");
        db.update("INSERT INTO account (id, username, role, created_at) VALUES (53, 'carol', 'USER', CURRENT_TIMESTAMP)");
        // 작품 40: 앨리스(관계도 101, 104), 밥(102, 103), 캐럴(105, 숨김). 작품 41: 밥만. 작품 42: 관계도 없음.
        db.update("INSERT INTO work (id, title, genre, created_at) VALUES (40, '같이 쓰던 작품', '판타지', TIMESTAMP '2026-12-01 10:00:00')");
        db.update("INSERT INTO work (id, title, created_at) VALUES (41, '밥 혼자', TIMESTAMP '2026-12-02 10:00:00')");
        db.update("INSERT INTO work (id, title, created_at) VALUES (42, '관계도 없음', TIMESTAMP '2026-12-03 10:00:00')");
        String map = "INSERT INTO map (id, work_id, owner_id, visibility, created_at, updated_at, version) VALUES (?, ?, ?, 'PUBLIC', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)";
        db.update(map, 101, 40, 51);
        db.update(map, 102, 40, 52);
        db.update(map, 103, 40, 52);
        db.update(map, 104, 40, 51);
        db.update(map, 105, 40, 53);
        db.update(map, 106, 41, 52);
        db.update("UPDATE map SET hidden_at = CURRENT_TIMESTAMP, hidden_reason = '예전 신고' WHERE id = 105");

        Flyway.configure().dataSource(ds).locations("classpath:db/migration/" + vendor).target("8").load().migrate();

        assertThat(db.queryForObject("SELECT owner_id FROM work WHERE id = 40", Long.class)).isEqualTo(51L);
        assertThat(db.queryForObject("SELECT owner_id FROM work WHERE id = 41", Long.class)).isEqualTo(52L);
        assertThat(db.queryForObject("SELECT owner_id FROM work WHERE id = 42", Long.class)).isNull();
        // 앨리스 관계도는 그대로 40
        assertThat(db.queryForList("SELECT id FROM map WHERE work_id = 40 ORDER BY id", Long.class)).containsExactly(101L, 104L);
        // 밥·캐럴은 각자 새 작품 하나씩 (밥의 두 관계도는 같은 새 작품)
        long bobWork = db.queryForObject("SELECT work_id FROM map WHERE id = 102", Long.class);
        long carolWork = db.queryForObject("SELECT work_id FROM map WHERE id = 105", Long.class);
        assertThat(db.queryForObject("SELECT work_id FROM map WHERE id = 103", Long.class)).isEqualTo(bobWork);
        assertThat(bobWork).isNotIn(40L, 41L, 42L);
        assertThat(carolWork).isNotIn(40L, 41L, 42L, bobWork);
        assertThat(db.queryForObject("SELECT owner_id FROM work WHERE id = ?", Long.class, bobWork)).isEqualTo(52L);
        assertThat(db.queryForObject("SELECT owner_id FROM work WHERE id = ?", Long.class, carolWork)).isEqualTo(53L);
        assertThat(db.queryForMap("SELECT title, genre FROM work WHERE id = ?", bobWork).values())
                .containsExactly("같이 쓰던 작품", "판타지");
        // 밥 혼자 쓰던 작품은 그대로
        assertThat(db.queryForObject("SELECT work_id FROM map WHERE id = 106", Long.class)).isEqualTo(41L);
        // 모든 관계도: 작품 주인 = 관계도 작성자 (새는 권한 없음)
        assertThat(db.queryForObject("SELECT COUNT(*) FROM map m JOIN work w ON w.id = m.work_id WHERE w.owner_id <> m.owner_id",
                Long.class)).isZero();
        // 숨김은 그대로 (공개로 바꾸지 않는다), 작업용 칸은 남지 않는다
        assertThat(db.queryForObject("SELECT COUNT(*) FROM map WHERE id = 105 AND hidden_at IS NOT NULL", Long.class)).isEqualTo(1L);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE LOWER(table_name) = 'work'"
                + " AND LOWER(column_name) = 'split_from'", Long.class)).isZero();
        // 새 작품 번호는 겹치지 않고 다음부터
        db.update("INSERT INTO work (title, created_at) VALUES ('새 작품', CURRENT_TIMESTAMP)");
        assertThat(db.queryForObject("SELECT MAX(id) FROM work", Long.class)).isGreaterThan(Math.max(bobWork, carolWork));
        db.update("DELETE FROM work WHERE title = '새 작품'");

        // V9: 같은 작성자의 관계도도 작품을 같이 쓰지 않는다 (관계도마다 작품 하나)
        Flyway.configure().dataSource(ds).locations("classpath:db/migration/" + vendor).load().migrate();
        assertThat(db.queryForObject("SELECT work_id FROM map WHERE id = 101", Long.class)).isEqualTo(40L);
        assertThat(db.queryForObject("SELECT work_id FROM map WHERE id = 102", Long.class)).isEqualTo(bobWork);
        assertThat(db.queryForObject("SELECT work_id FROM map WHERE id = 105", Long.class)).isEqualTo(carolWork);
        assertThat(db.queryForObject("SELECT work_id FROM map WHERE id = 106", Long.class)).isEqualTo(41L);
        long alice2 = db.queryForObject("SELECT work_id FROM map WHERE id = 104", Long.class);
        long bob2 = db.queryForObject("SELECT work_id FROM map WHERE id = 103", Long.class);
        assertThat(alice2).isNotIn(40L, 41L, 42L, bobWork, carolWork);
        assertThat(bob2).isNotIn(40L, 41L, 42L, bobWork, carolWork, alice2);
        assertThat(db.queryForObject("SELECT owner_id FROM work WHERE id = ?", Long.class, alice2)).isEqualTo(51L);
        assertThat(db.queryForObject("SELECT owner_id FROM work WHERE id = ?", Long.class, bob2)).isEqualTo(52L);
        assertThat(db.queryForMap("SELECT title, genre FROM work WHERE id = ?", alice2).values())
                .containsExactly("같이 쓰던 작품", "판타지");
        assertThat(db.queryForObject("SELECT COUNT(*) FROM (SELECT work_id FROM map GROUP BY work_id HAVING COUNT(*) > 1) x",
                Long.class)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM map m JOIN work w ON w.id = m.work_id WHERE w.owner_id <> m.owner_id",
                Long.class)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM map WHERE id = 105 AND hidden_at IS NOT NULL", Long.class)).isEqualTo(1L);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE LOWER(table_name) = 'work'"
                + " AND LOWER(column_name) = 'split_map'", Long.class)).isZero();
        // 한 관계도의 작품 이름을 고쳐도 같은 작성자의 다른 관계도는 그대로
        db.update("UPDATE work SET title = '앨리스 고침' WHERE id = 40");
        assertThat(db.queryForObject("SELECT title FROM work WHERE id = ?", String.class, alice2)).isEqualTo("같이 쓰던 작품");
        db.update("INSERT INTO work (title, created_at) VALUES ('새 작품', CURRENT_TIMESTAMP)");
        assertThat(db.queryForObject("SELECT MAX(id) FROM work", Long.class)).isGreaterThan(Math.max(alice2, bob2));
    }
}
