package com.example.charactermap.access;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.SnapshotRepository;
import com.example.charactermap.support.ApiTest;
import com.example.charactermap.support.Fill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 역할 6가지 × 공개 상태 2가지 × 모든 길 (정책 5장 권한 표, 2026-12-10 결정).
 * 역할: 비회원, 비멤버 회원, 공동작업자, 작성자, 빠진 멤버(로그인한 채로 빠짐), 운영자.
 * 길: 홈 목록, 작품 찾기·작품 페이지, 관계도·확인 창·시점, 사진, 연산(REST), 사진 올리기, 놓친 연산 받기, 멤버 목록, 작성자 전용.
 * 실시간 연결(WebSocket)은 live/SocketTest가 같은 역할로 본다. PNG 내보내기는 화면에서 만들고 서버는 사진 길만 쓴다.
 */
class RoleMatrixTest extends ApiTest {
    enum Who { ANON, STRANGER, EDITOR, OWNER, REMOVED, ADMIN }

    @Autowired MemberRepository members;
    @Autowired SnapshotRepository snapshots;
    @Autowired TransactionTemplate tx;

    Account owner, editor, removed, stranger;
    long mapId, snapId, workId;
    String title;
    final Map<Who, MockHttpSession> sessions = new EnumMap<>(Who.class);
    static final AtomicInteger OPS = new AtomicInteger();

    static Stream<Arguments> cases() {
        return Stream.of(Who.values()).flatMap(w -> Stream.of(Arguments.of(w, Visibility.PRIVATE), Arguments.of(w, Visibility.PUBLIC)));
    }

    @BeforeEach
    void setUp() throws Exception {
        owner = member("owner");
        editor = member("editor");
        removed = member("removed");
        stranger = member("stranger");
        title = "역할표 " + System.nanoTime();
        tx.executeWithoutResult(s -> {
            Work w = works.save(new Work(title));
            RelMap m = new RelMap(w, owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            members.save(new MapMember(m, editor, 1));
            members.save(new MapMember(m, removed, 2));
            mapId = m.getId();
            workId = w.getId();
            snapId = m.getSnapshots().get(0).getId();
        });
        new Fill(tx, snapshots).photo(snapId, "가", new byte[]{1, 2, 3}, "image/jpeg");
        sessions.put(Who.OWNER, login(owner));
        sessions.put(Who.EDITOR, login(editor));
        sessions.put(Who.REMOVED, login(removed)); // 로그인한 채로 있다가
        sessions.put(Who.STRANGER, login(stranger));
        sessions.put(Who.ADMIN, loginAdmin());
        // 작성자가 뺀다: 같은 세션의 다음 요청부터 바로 권한이 없다
        mvc.perform(delete("/api/maps/" + mapId + "/members/" + removed.getId()).session(sessions.get(Who.OWNER)).with(csrf()))
                .andExpect(status().isNoContent());
    }

    private MockHttpServletRequestBuilder as(Who who, MockHttpServletRequestBuilder b) {
        MockHttpSession s = sessions.get(who);
        return s == null ? b.with(csrf()) : b.session(s).with(csrf());
    }

    private MockHttpServletRequestBuilder op(String body) {
        return json(post("/api/maps/" + mapId + "/ops"), "{\"clientOpId\":\"m" + OPS.incrementAndGet() + "\"," + body.substring(1));
    }

    @ParameterizedTest(name = "{0} · {1}")
    @MethodSource("cases")
    void everyPathFollowsTheSameRule(Who who, Visibility v) throws Exception {
        tx.executeWithoutResult(s -> maps.getOrThrow(mapId).setVisibility(v));
        boolean member = who == Who.OWNER || who == Who.EDITOR;
        boolean open = v == Visibility.PUBLIC;
        boolean canRead = member || open || who == Who.ADMIN;
        int read = canRead ? 200 : 404;
        // 고치기: 멤버만. 볼 수 없으면 404(있는지도 모름), 비회원 401, 볼 수만 있으면 403
        int write = member ? 200 : !canRead ? 404 : who == Who.ANON ? 401 : 403;
        // 바꾸는 요청(POST·PUT·PATCH·DELETE)은 비회원이면 보안 필터가 먼저 401 (어느 관계도든 같은 답이라 있는지 알 수 없다)
        int change = who == Who.ANON ? 401 : write;
        String role = switch (who) {
            case OWNER -> "owner";
            case EDITOR -> "editor";
            case ADMIN -> "admin";
            default -> "viewer";
        };

        // 상세: 관계도, 확인 창, 시점
        mvc.perform(as(who, get("/api/maps/" + mapId))).andExpect(status().is(read));
        mvc.perform(as(who, get("/api/maps/" + mapId + "/brief"))).andExpect(status().is(read));
        mvc.perform(as(who, get("/api/snapshots/" + snapId))).andExpect(status().is(read));
        if (canRead) mvc.perform(as(who, get("/api/maps/" + mapId))).andExpect(jsonPath("$.role").value(role));
        // 사진 (PNG 내보내기도 이 길로 사진을 받는다)
        mvc.perform(as(who, get("/api/snapshots/" + snapId + "/photo").param("name", "가"))).andExpect(status().is(read));

        // 고치기: REST 연산, 사진 올리기·지우기
        mvc.perform(as(who, op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"나\"}"))).andExpect(status().is(change));
        mvc.perform(as(who, op("{\"type\":\"affiliation.add\",\"name\":\"가문" + OPS.get() + "\"}"))).andExpect(status().is(change));
        mvc.perform(as(who, op("{\"type\":\"position.clear\",\"snapshotId\":" + snapId + "}"))).andExpect(status().is(change));
        mvc.perform(as(who, put("/api/snapshots/" + snapId + "/photo").param("name", "다").content(new byte[]{9})
                .contentType("image/png"))).andExpect(status().is(change));
        mvc.perform(as(who, delete("/api/snapshots/" + snapId + "/photo").param("name", "가")))
                .andExpect(status().is(member ? 204 : change));
        // 다시 연결한 뒤 놓친 연산 받기 (소켓 hello와 같은 규칙)
        mvc.perform(as(who, get("/api/maps/" + mapId + "/ops").param("after", "0"))).andExpect(status().is(write));
        // 멤버 목록도 멤버만
        mvc.perform(as(who, get("/api/maps/" + mapId + "/members"))).andExpect(status().is(change));

        // 작성자만: 공개 범위, 초대 (운영자도 못 함)
        int ownerOnly = who == Who.OWNER ? 200 : change == 200 ? 403 : change;
        mvc.perform(as(who, json(patch("/api/maps/" + mapId), "{\"visibility\":\"" + v.name().toLowerCase() + "\"}")))
                .andExpect(status().is(ownerOnly));
        mvc.perform(as(who, json(post("/api/maps/" + mapId + "/invites"), "{\"email\":\"nobody@example.com\"}")))
                .andExpect(status().is(who == Who.OWNER ? 404 : ownerOnly)); // 작성자는 "그런 회원 없음" 404 (NO_MEMBER)

        // 목록: 작품 찾기와 작품 페이지는 전체 공개만 센다 (운영자도 같은 목록)
        mvc.perform(as(who, get("/api/works").param("q", title)))
                .andExpect(jsonPath("$[0].mapCount").value(open ? 1 : 0));
        var page = mvc.perform(as(who, get("/api/works/" + workId + "/maps"))).andExpect(status().isOk());
        if (open) page.andExpect(jsonPath("$.maps[*].mapId", contains((int) mapId)));
        else page.andExpect(jsonPath("$.maps", hasSize(0)));
        // 홈: 내 관계도는 작성자, 참여 중은 공동작업자만. 빠진 멤버에게서는 바로 사라진다
        var home = mvc.perform(as(who, get("/api/home"))).andExpect(status().isOk());
        home.andExpect(jsonPath("$.maps[*].mapId", who == Who.OWNER ? hasItem((int) mapId) : not(hasItem((int) mapId))));
        home.andExpect(jsonPath("$.joined[*].mapId", who == Who.EDITOR ? hasItem((int) mapId) : not(hasItem((int) mapId))));
    }
}
