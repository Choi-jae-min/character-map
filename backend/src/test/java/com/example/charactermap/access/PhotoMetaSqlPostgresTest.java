package com.example.charactermap.access;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * PhotoMetaSqlTest를 Postgres 16에서, 카드 100장 × 사진 1,990,000바이트(2MB 한도 바로 아래)로.
 * SQL은 Hibernate가 아니라 DB 서버 로그(log_statement=all)에서 읽는다. 앱이 JDBC로 직접 보낸 것까지 모두 보인다.
 * 바인드 값(사진 바이트)은 로그에 남기지 않는다 (log_parameter_max_length=0). Docker가 없으면 건너뛴다.
 */
@Testcontainers(disabledWithoutDocker = true)
class PhotoMetaSqlPostgresTest extends PhotoMetaSqlTest {
    @Container
    static PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16")
            .withCommand("postgres", "-c", "log_statement=all", "-c", "log_parameter_max_length=0",
                    "-c", "log_parameter_max_length_on_error=0", "-c", "log_min_error_statement=panic");

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired JdbcTemplate jdbc;

    @Override
    protected int photoBytes() { return 1_990_000; }

    /** DB 서버 로그에서 두 표시 사이의 문장들. */
    @Override
    protected List<String> sqlDuring(ThrowingRunnable body) throws Exception {
        String mark = UUID.randomUUID().toString();
        jdbc.queryForObject("select 'mark-start-" + mark + "'", String.class);
        body.run();
        jdbc.queryForObject("select 'mark-end-" + mark + "'", String.class);
        String logs = pg.getLogs();
        int from = logs.indexOf("mark-start-" + mark), to = logs.indexOf("mark-end-" + mark);
        List<String> lines = Arrays.stream(logs.substring(from, to).split("\n"))
                .filter(l -> l.contains("LOG:  execute") || l.contains("LOG:  statement:"))
                .map(l -> l.replaceFirst("^.*?LOG:  (execute [^:]*|statement): ", ""))
                .toList();
        System.out.println("[pg sql log] " + lines.size() + " statements");
        lines.stream().filter(l -> l.toLowerCase().contains("character_card")).limit(8)
                .forEach(l -> System.out.println("[pg sql log] " + l));
        return lines;
    }
}
