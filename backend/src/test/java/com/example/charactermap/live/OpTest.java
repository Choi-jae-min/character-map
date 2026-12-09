package com.example.charactermap.live;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.OpRepository;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 한 줄 단위 편집 (정책 5장): 충돌, 중복 요청, 위치는 마지막 값, 놓친 연산 다시 받기. */
class OpTest extends ApiTest {
    private static final AtomicInteger CID = new AtomicInteger();

    @Autowired MemberRepository members;
    @Autowired OpRepository ops;
    @Autowired TransactionTemplate tx;
    @Autowired JsonMapper jsonMapper;

    Account owner, editor;
    MockHttpSession ownerS, editorS;
    long mapId, snapId;

    @BeforeEach
    void setUp() throws Exception {
        owner = member("owner");
        editor = member("editor");
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("편집 시험")), owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            members.save(new MapMember(m, editor, 1));
            mapId = m.getId();
            snapId = m.getSnapshots().get(0).getId();
        });
        ownerS = login(owner);
        editorS = login(editor);
    }

    private ResultActions op(MockHttpSession s, String cid, String body) throws Exception {
        String full = "{\"clientOpId\":\"" + cid + "\"," + body.substring(1);
        return mvc.perform(json(post("/api/maps/" + mapId + "/ops"), full).session(s).with(csrf()));
    }

    private ResultActions op(MockHttpSession s, String body) throws Exception {
        return op(s, "c" + CID.incrementAndGet(), body);
    }

    private JsonNode data(ResultActions r) throws Exception {
        return jsonMapper.readTree(body(r.andExpect(status().isOk()).andReturn())).path("data");
    }

    private long addRelation(String a, String b, String label) throws Exception {
        JsonNode d = data(op(ownerS, "{\"type\":\"relation.add\",\"snapshotId\":" + snapId
                + ",\"a\":\"" + a + "\",\"b\":\"" + b + "\",\"label\":\"" + label + "\"}"));
        return d.path("relation").path("id").asLong();
    }

    @Test
    void sameLineEditedTwiceGivesConflictWithBothVersions() throws Exception {
        long id = addRelation("가", "나", "친구");
        op(editorS, "{\"type\":\"relation.update\",\"id\":" + id + ",\"rev\":1,\"label\":\"연인\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.relation.rev").value(2));
        // 작성자는 아직 rev 1을 보고 있다
        op(ownerS, "{\"type\":\"relation.update\",\"id\":" + id + ",\"rev\":1,\"label\":\"원수\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.detail").value(editor.getUsername() + "님이 방금 이 줄을 고쳤어요."))
                .andExpect(jsonPath("$.by").value(editor.getUsername()))
                .andExpect(jsonPath("$.mine.label").value("원수"))
                .andExpect(jsonPath("$.theirs.label").value("연인"))
                .andExpect(jsonPath("$.theirs.rev").value(2));
        // 저장되지 않았다. 새 rev로 다시 보내면 된다
        mvc.perform(get("/api/snapshots/" + snapId).session(ownerS)).andExpect(jsonPath("$.relations[0].label").value("연인"));
        op(ownerS, "{\"type\":\"relation.update\",\"id\":" + id + ",\"rev\":2,\"label\":\"원수\"}").andExpect(status().isOk());
        // 지우기도 rev를 본다
        op(editorS, "{\"type\":\"relation.delete\",\"id\":" + id + ",\"rev\":2}").andExpect(status().isConflict());
        op(editorS, "{\"type\":\"relation.delete\",\"id\":" + id + ",\"rev\":3}").andExpect(status().isOk());
    }

    @Test
    void sameClientOpIdAppliesOnce() throws Exception {
        String body = "{\"type\":\"relation.add\",\"snapshotId\":" + snapId + ",\"a\":\"가\",\"b\":\"나\",\"label\":\"친구\"}";
        String first = body(op(ownerS, "dup-1", body).andExpect(status().isOk()).andReturn());
        String again = body(op(ownerS, "dup-1", body).andExpect(status().isOk()).andReturn());
        assertThat(again).isEqualTo(first);
        mvc.perform(get("/api/snapshots/" + snapId).session(ownerS)).andExpect(jsonPath("$.relations", hasSize(1)));
        mvc.perform(get("/api/maps/" + mapId).session(ownerS)).andExpect(jsonPath("$.version").value(1));
        // 다른 사람이 같은 번호를 써도 따로 센다
        op(editorS, "dup-1", body).andExpect(status().isOk()).andExpect(jsonPath("$.seq").value(2));
    }

    @Test
    void lastPositionWinsWithoutRev() throws Exception {
        addRelation("가", "나", "친구");
        long card = jsonMapper.readTree(body(mvc.perform(get("/api/snapshots/" + snapId).session(ownerS)).andReturn()))
                .path("cards").get(0).path("id").asLong();
        op(ownerS, "{\"type\":\"position.set\",\"id\":" + card + ",\"x\":10,\"y\":20}").andExpect(status().isOk());
        op(editorS, "{\"type\":\"position.set\",\"id\":" + card + ",\"x\":30.5,\"y\":40}").andExpect(status().isOk());
        mvc.perform(get("/api/snapshots/" + snapId).session(ownerS))
                .andExpect(jsonPath("$.cards[0].x").value(30.5)).andExpect(jsonPath("$.cards[0].y").value(40.0));
        op(ownerS, "{\"type\":\"position.set\",\"id\":" + card + ",\"x\":1}").andExpect(status().isBadRequest());
    }

    @Test
    void deletingCardRemovesItsRelations() throws Exception {
        addRelation("가", "나", "친구");
        addRelation("나", "다", "원수");
        JsonNode snap = jsonMapper.readTree(body(mvc.perform(get("/api/snapshots/" + snapId).session(ownerS)).andReturn()));
        long na = 0;
        for (JsonNode c : snap.path("cards")) if (c.path("name").asString().equals("나")) na = c.path("id").asLong();
        op(editorS, "{\"type\":\"card.delete\",\"id\":" + na + ",\"rev\":1}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.relations", hasSize(2)));
        mvc.perform(get("/api/snapshots/" + snapId).session(ownerS))
                .andExpect(jsonPath("$.relations", hasSize(0))).andExpect(jsonPath("$.cards[*].name", containsInAnyOrder("가", "다")));
    }

    @Test
    void cardAffiliationAndSnapshotOps() throws Exception {
        long aff = data(op(ownerS, "{\"type\":\"affiliation.add\",\"name\":\"기사단\"}")).path("id").asLong();
        long card = data(op(ownerS, "{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"카엘\"}")).path("id").asLong();
        op(editorS, "{\"type\":\"card.update\",\"id\":" + card + ",\"rev\":1,\"description\":\"호위\",\"main\":true,\"affiliations\":[" + aff + ",999]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.affiliations", contains((int) aff)))
                .andExpect(jsonPath("$.data.main").value(true));
        op(editorS, "{\"type\":\"card.update\",\"id\":" + card + ",\"rev\":2,\"clearMain\":true}")
                .andExpect(jsonPath("$.data.main").value(nullValue())).andExpect(jsonPath("$.data.description").value("호위"));
        op(ownerS, "{\"type\":\"affiliation.update\",\"id\":" + aff + ",\"rev\":1,\"name\":\"흑기사단\"}").andExpect(status().isOk());
        long copy = data(op(ownerS, "{\"type\":\"snapshot.add\",\"name\":\"2부\",\"copyFrom\":" + snapId + ",\"episode\":40}")).path("id").asLong();
        mvc.perform(get("/api/snapshots/" + copy).session(ownerS))
                .andExpect(jsonPath("$.episode").value(40)).andExpect(jsonPath("$.cards[0].description").value("호위"));
        op(ownerS, "{\"type\":\"snapshot.update\",\"id\":" + copy + ",\"rev\":1,\"clearEpisode\":true}")
                .andExpect(jsonPath("$.data.episode").value(nullValue()));
        op(ownerS, "{\"type\":\"affiliation.delete\",\"id\":" + aff + ",\"rev\":2}").andExpect(status().isOk());
        mvc.perform(get("/api/snapshots/" + snapId).session(ownerS)).andExpect(jsonPath("$.cards[0].affiliations", hasSize(0)));
    }

    @Test
    void badOpsAreRejected() throws Exception {
        op(ownerS, "{\"type\":\"relation.fly\"}").andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/maps/" + mapId + "/ops"), "{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"가\"}")
                .session(ownerS).with(csrf())).andExpect(status().isBadRequest());
        long id = addRelation("가", "나", "친구");
        op(ownerS, "{\"type\":\"relation.update\",\"id\":" + id + ",\"label\":\"x\"}").andExpect(status().isBadRequest());
        op(ownerS, "{\"type\":\"relation.add\",\"snapshotId\":" + snapId + ",\"a\":\"가\",\"b\":\"가\",\"label\":\"x\"}").andExpect(status().isBadRequest());
        op(ownerS, "{\"type\":\"relation.add\",\"snapshotId\":" + snapId + ",\"a\":\"가\",\"b\":\"나\",\"label\":\"x\",\"kind\":\"sideways\"}").andExpect(status().isBadRequest());
    }

    /** 다른 관계도의 줄 번호를 넣어도 못 고친다. */
    @Test
    void cannotTouchOtherMapsRecords() throws Exception {
        long[] other = new long[2];
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("남의 것")), owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            other[0] = m.getId();
            other[1] = m.getSnapshots().get(0).getId();
        });
        String body = "{\"clientOpId\":\"x1\",\"type\":\"relation.add\",\"snapshotId\":" + other[1] + ",\"a\":\"가\",\"b\":\"나\",\"label\":\"친구\"}";
        // 편집자는 이 관계도(mapId) 멤버지만 other 관계도의 시점을 넣어 보낸다
        mvc.perform(json(post("/api/maps/" + mapId + "/ops"), body).session(editorS).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(json(post("/api/maps/" + other[0] + "/ops"), body).session(editorS).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void tooManyMissedOpsAskForReload() throws Exception {
        int n = com.example.charactermap.service.OpService.REPLAY_MAX + 1;
        java.util.List<com.example.charactermap.domain.MapOp> rows = new java.util.ArrayList<>();
        for (int i = 1; i <= n; i++) {
            rows.add(new com.example.charactermap.domain.MapOp(mapId, i, owner.getId(), "r" + i, "position.set", null, "{\"seq\":" + i + "}"));
        }
        ops.saveAll(rows);
        // 501개 놓쳤으면 다시 읽기, 딱 500개면 그대로 돌려준다
        mvc.perform(get("/api/maps/" + mapId + "/ops").param("after", "0").session(editorS))
                .andExpect(jsonPath("$.reload").value(true)).andExpect(jsonPath("$.ops", hasSize(0)));
        mvc.perform(get("/api/maps/" + mapId + "/ops").param("after", "1").session(editorS))
                .andExpect(jsonPath("$.reload").value(false)).andExpect(jsonPath("$.ops", hasSize(n - 1)));
    }

    @Test
    void missedOpsComeBackInOrder() throws Exception {
        addRelation("가", "나", "친구");
        addRelation("나", "다", "원수");
        addRelation("다", "라", "동료");
        mvc.perform(get("/api/maps/" + mapId + "/ops").param("after", "1").session(editorS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seq").value(3))
                .andExpect(jsonPath("$.reload").value(false))
                .andExpect(jsonPath("$.ops[*].seq", contains(2, 3)))
                .andExpect(jsonPath("$.ops[1].data.relation.label").value("동료"))
                .andExpect(jsonPath("$.ops[1].by").value(owner.getUsername()));
        mvc.perform(get("/api/maps/" + mapId + "/ops").param("after", "3").session(editorS)).andExpect(jsonPath("$.ops", hasSize(0)));
        // 기록이 빠져 있으면(오래돼 지움 등) 전체를 다시 불러오게 한다
        tx.executeWithoutResult(s -> ops.deleteAll(ops.findByMapIdAndSeqGreaterThanOrderBySeqAsc(mapId, 0, org.springframework.data.domain.Limit.of(1))));
        mvc.perform(get("/api/maps/" + mapId + "/ops").param("after", "0").session(editorS)).andExpect(jsonPath("$.reload").value(true));
    }
}
