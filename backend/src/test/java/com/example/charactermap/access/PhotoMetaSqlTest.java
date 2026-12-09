package com.example.charactermap.access;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.service.OpService;
import com.example.charactermap.support.ApiTest;
import com.example.charactermap.support.Fill;
import com.example.charactermap.support.SqlLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 카드가 많고 사진이 큰 관계도에서 메타데이터를 읽는 길은 사진 bytea(photo 칸)를 select하지 않는다.
 * 시점 상세, 관계도(시점 목록), brief, 홈, 작품 목록·작품 페이지, 소켓 다시 잇기(replay), 연산 적용, 시점 복사.
 * 사진은 GET /api/snapshots/{id}/photo로 한 장씩만 읽는다.
 * 여기(H2)는 Hibernate가 보내는 SQL을 모두 모아서 본다. Postgres 판(PhotoMetaSqlPostgresTest)은 카드 100장 × 2MB 가까운 사진으로,
 * DB 서버 로그(log_statement=all)를 직접 본다.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.example.charactermap.support.SqlLog")
class PhotoMetaSqlTest extends ApiTest {
    static final int CARDS = 100;
    private static final AtomicInteger OPS = new AtomicInteger();

    @Autowired SnapshotRepository snapshots;
    @Autowired TransactionTemplate tx;
    @Autowired OpService opService;

    Account owner;
    long mapId, snapId, workId;
    MockHttpSession session;

    /** 사진 한 장 크기. H2는 메모리 DB라 작게, Postgres 판은 2MB 가까이. */
    protected int photoBytes() { return 20_000; }

    /** body를 하는 동안 DB로 간 SQL. */
    protected List<String> sqlDuring(ThrowingRunnable body) throws Exception {
        SqlLog.clear();
        body.run();
        return SqlLog.all();
    }

    @FunctionalInterface
    protected interface ThrowingRunnable { void run() throws Exception; }

    @BeforeEach
    void setUp() throws Exception {
        owner = member("photometa");
        tx.executeWithoutResult(s -> {
            Work w = works.save(new Work("사진 많은 관계도"));
            RelMap m = new RelMap(w, owner);
            m.addSnapshot("처음", "");
            m.setVisibility(Visibility.PUBLIC);
            maps.save(m);
            mapId = m.getId();
            workId = w.getId();
            snapId = m.getSnapshots().get(0).getId();
        });
        Fill fill = new Fill(tx, snapshots);
        byte[] big = new byte[photoBytes()];
        for (int i = 0; i < big.length; i++) big[i] = (byte) i;
        for (int i = 0; i < CARDS; i++) fill.photo(snapId, "인물" + i, big, "image/jpeg");
        session = login(owner);
    }

    private MockHttpServletRequestBuilder op(String body) {
        String withId = "{\"clientOpId\":\"pm" + OPS.incrementAndGet() + "\"," + body.substring(1);
        return json(post("/api/maps/" + mapId + "/ops"), withId).session(session).with(csrf());
    }

    @Test
    void metadataReadsNeverSelectPhoto() throws Exception {
        List<String> sql = sqlDuring(() -> {
            // 시점 상세: 카드 100장, 사진은 번호·URL만
            mvc.perform(get("/api/snapshots/" + snapId).session(session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.cards.length()").value(CARDS))
                    .andExpect(jsonPath("$.cards[0].hasPhoto").value(true))
                    .andExpect(jsonPath("$.cards[0].photoVersion").value(1))
                    .andExpect(jsonPath("$.cards[0].photoUrl").value(org.hamcrest.Matchers.startsWith("/api/snapshots/" + snapId + "/photo?name=")))
                    .andExpect(jsonPath("$.cards[0].photo").doesNotExist());
            // 관계도(시점 목록), brief
            mvc.perform(get("/api/maps/" + mapId).session(session)).andExpect(status().isOk());
            mvc.perform(get("/api/maps/" + mapId + "/brief")).andExpect(status().isOk());
            // 홈, 작품 목록, 작품 페이지
            mvc.perform(get("/api/home").session(session)).andExpect(status().isOk());
            mvc.perform(get("/api/home")).andExpect(status().isOk());
            mvc.perform(get("/api/works")).andExpect(status().isOk());
            mvc.perform(get("/api/works/" + workId + "/maps")).andExpect(status().isOk());
            // 소켓 다시 잇기: 놓친 연산(replay). reload=true면 화면은 위의 REST(관계도·시점 상세)를 다시 부른다.
            opService.since(mapId, 0);
            // 카드를 읽는 연산 (시점의 카드 목록을 읽는다)
            mvc.perform(op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"새 인물\"}")).andExpect(status().isOk());
        });
        assertThat(sql).as("Hibernate가 보낸 SQL").isNotEmpty();
        assertThat(sql).as("카드 표를 읽긴 한다").anyMatch(s -> s.toLowerCase().contains("character_card"));
        assertThat(SqlLog.photoSelects(sql)).as("photo 칸을 select한 SQL").isEmpty();
    }

    @Test
    void copyingSnapshotKeepsPhotosWithoutReadingThem() throws Exception {
        List<String> sql = sqlDuring(() -> mvc.perform(op("{\"type\":\"snapshot.add\",\"name\":\"둘째\",\"copyFrom\":" + snapId + "}"))
                .andExpect(status().isOk()));
        assertThat(SqlLog.photoSelects(sql)).as("시점 복사 중 photo 칸을 select한 SQL").isEmpty();

        long copied = tx.execute(s -> maps.getOrThrow(mapId).latestSnapshot().getId());
        byte[] got = mvc.perform(get("/api/snapshots/" + copied + "/photo").param("name", "인물7").session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(got).hasSize(photoBytes());
        assertThat(got[5]).isEqualTo((byte) 5);
    }
}
