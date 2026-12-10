package com.example.charactermap.db;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** H2(내 컴퓨터 기본 DB)에서 같은 이전 시험. Docker 없이도 늘 돈다. */
class H2MigrationTest {
    @Test
    void h2LegacyDataMovesToMaps() {
        MigrationTest.check(new DriverManagerDataSource("jdbc:h2:mem:legacy;DB_CLOSE_DELAY=-1", "sa", ""), "h2");
    }

    @Test
    void h2SharedWorksAreSplitByMapOwner() {
        MigrationTest.splitShared(new DriverManagerDataSource("jdbc:h2:mem:legacy_split;DB_CLOSE_DELAY=-1", "sa", ""), "h2");
    }
}
