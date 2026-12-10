package com.example.charactermap.config;

import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.WorkRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.InputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** dev·운영은 예시 관계도를 넣지 않는다: 관계도를 모두 지운 뒤 다시 켜도 빈 채로 남는다. */
@SpringBootTest(properties = {"app.sample-data=false", "spring.datasource.url=jdbc:h2:mem:noseed;DB_CLOSE_DELAY=-1"})
class SampleDataTest {
    @Autowired WorkRepository works;
    @Autowired MapRepository maps;

    @Test
    void emptyDbStaysEmptyWhenOff() {
        assertThat(works.count()).isZero();
        assertThat(maps.count()).isZero();
    }

    @Test
    void devAndProdTurnItOff() throws Exception {
        for (String env : new String[]{"dev", "prod"}) {
            Properties p = new Properties();
            try (InputStream in = getClass().getResourceAsStream("/application-" + env + ".properties")) {
                p.load(in);
            }
            assertThat(p.getProperty("app.sample-data")).as(env).isEqualTo("false");
        }
    }
}
