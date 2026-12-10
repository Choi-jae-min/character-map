package com.example.charactermap.admin;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** AdminRemovalTest를 Postgres 16에서: plpgsql 덧붙이기만 트리거와 외래 키 없음을 실제 DB로 본다. Docker가 없으면 건너뛴다. */
@Testcontainers(disabledWithoutDocker = true)
class AdminRemovalPostgresTest extends AdminRemovalTest {
    @Container
    static PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }
}
