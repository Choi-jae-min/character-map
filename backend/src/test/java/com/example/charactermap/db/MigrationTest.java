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

    @Test
    void postgresLegacyDataMovesToMaps() {
        DataSource ds = new DriverManagerDataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
        check(ds, "postgresql");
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
}
