package com.example.charactermap.live;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** OpRaceTest를 Postgres 16에서 (운영과 같은 행 잠금·순서 번호). Docker가 없으면 건너뛴다. */
@Testcontainers(disabledWithoutDocker = true)
class OpRacePostgresTest extends OpRaceTest {
    @Container
    static PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }
}
