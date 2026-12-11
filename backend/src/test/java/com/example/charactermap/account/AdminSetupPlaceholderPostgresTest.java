package com.example.charactermap.account;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * dev 서버와 같은 길: 빈 Postgres 16에 Flyway V1..끝까지 → V2가 만든 운영자 자리(id 1, admin, 비밀번호·이메일 없음)가 남은 채로
 * 서버가 켜지고, 값은 deploy.sh가 env/dev.env에 쓰는 이름(ADMIN_USERNAME·ADMIN_PASSWORD·ADMIN_EMAIL)으로만 들어온다.
 * 켜지는 동안 AdminSetup이 그 줄을 채워야 한다. Docker가 없으면 건너뛴다.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "app.sample-data=false",
        // 시험 설정(boss)을 지우고 main application.properties와 같은 연결로: 환경 변수 이름 → app.admin.*
        "app.admin.username=${ADMIN_USERNAME:}",
        "app.admin.password=${ADMIN_PASSWORD:}",
        "app.admin.email=${ADMIN_EMAIL:}",
        "ADMIN_USERNAME=admin",
        "ADMIN_PASSWORD=Fake0Pass0Word0Only0For0Tests000",
        "ADMIN_EMAIL=Owner@Example.com"})
class AdminSetupPlaceholderPostgresTest {
    @Container
    static PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder encoder;

    @Test
    void v2PlaceholderAdminIsFilledOnStartupFromEnvNames() {
        Map<String, Object> row = db.queryForMap(
                "SELECT id, username, email, email_verified_at IS NOT NULL AS verified, password_hash FROM account WHERE role = 'ADMIN'");
        assertThat(row.get("id")).isEqualTo(1L);
        assertThat(row.get("username")).isEqualTo("admin");
        assertThat(row.get("email")).isEqualTo("owner@example.com");
        assertThat(row.get("verified")).isEqualTo(true);
        assertThat(encoder.matches("Fake0Pass0Word0Only0For0Tests000", (String) row.get("password_hash"))).isTrue();
    }
}
