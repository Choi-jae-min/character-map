package com.example.charactermap.access;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 권한 표 시험 (정책 5장): 역할 5가지(작성자·공동작업자·비멤버 회원·비회원·운영자) × 공개 상태 2가지 × 대상(API, 사진).
 * 소켓은 5단계 시험에서 본다.
 */
class AccessTest extends ApiTest {
    enum Who { OWNER, EDITOR, STRANGER, ANON, ADMIN }

    @Autowired MemberRepository members;
    @Autowired com.example.charactermap.repository.SnapshotRepository snapshots;
    @Autowired TransactionTemplate tx;

    Account owner, editor, stranger, admin;
    long mapId, snapId;

    @BeforeEach
    void setUp() {
        owner = member("owner");
        editor = member("editor");
        stranger = member("stranger");
        admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        tx.executeWithoutResult(s -> {
            Work w = works.save(new Work("권한 시험", owner));
            RelMap m = new RelMap(w, owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            members.save(new MapMember(m, editor, 1));
            mapId = m.getId();
            snapId = m.getSnapshots().get(0).getId();
        });
        new com.example.charactermap.support.Fill(tx, snapshots).photo(snapId, "가", new byte[]{1, 2, 3}, "image/jpeg");
    }

    private void visibility(Visibility v) {
        tx.executeWithoutResult(s -> maps.getOrThrow(mapId).setVisibility(v));
    }

    private static final java.util.concurrent.atomic.AtomicInteger OPS = new java.util.concurrent.atomic.AtomicInteger();

    /** 연산 하나. clientOpId는 매번 새로. */
    private MockHttpServletRequestBuilder op(String body) {
        String withId = "{\"clientOpId\":\"t" + OPS.incrementAndGet() + "\"," + body.substring(1);
        return json(post("/api/maps/" + mapId + "/ops"), withId);
    }

    private final java.util.Map<Who, MockHttpSession> sessions = new java.util.EnumMap<>(Who.class);

    /** 역할마다 한 번만 로그인한다 (로그인 요청 제한에 걸리지 않게). */
    private MockHttpServletRequestBuilder as(Who who, MockHttpServletRequestBuilder b) throws Exception {
        MockHttpSession s = sessions.get(who);
        if (s == null && who != Who.ANON) {
            s = switch (who) {
                case OWNER -> login(owner);
                case EDITOR -> login(editor);
                case STRANGER -> login(stranger);
                default -> loginAdmin();
            };
            sessions.put(who, s);
        }
        return s == null ? b.with(csrf()) : b.session(s).with(csrf());
    }

    @ParameterizedTest
    @EnumSource(Who.class)
    void privateMap(Who who) throws Exception {
        visibility(Visibility.PRIVATE);
        boolean member = who == Who.OWNER || who == Who.EDITOR;
        // 운영자는 비공개 관계도도 보지만 고치지 못한다 (2026-12-10 결정)
        int read = member || who == Who.ADMIN ? 200 : 404;
        int write = member ? 200 : who == Who.ANON ? 401 : who == Who.ADMIN ? 403 : 404;

        mvc.perform(as(who, get("/api/maps/" + mapId))).andExpect(status().is(read));
        mvc.perform(as(who, get("/api/snapshots/" + snapId))).andExpect(status().is(read));
        mvc.perform(as(who, get("/api/snapshots/" + snapId + "/photo").param("name", "가"))).andExpect(status().is(read));
        mvc.perform(as(who, op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"나\"}"))).andExpect(status().is(write));
        mvc.perform(as(who, op("{\"type\":\"affiliation.add\",\"name\":\"가문\"}"))).andExpect(status().is(write));
        // 놓친 연산 다시 받기는 고칠 수 있는 멤버만. 볼 수 없는 사람에게는 있는지도 알리지 않는다
        mvc.perform(as(who, get("/api/maps/" + mapId + "/ops"))).andExpect(status().is(member ? 200 : who == Who.ADMIN ? 403 : 404));
        if (who == Who.ADMIN) {
            mvc.perform(as(who, get("/api/maps/" + mapId))).andExpect(jsonPath("$.role").value("admin"));
        }
        if (member) {
            mvc.perform(as(who, get("/api/snapshots/" + snapId + "/photo").param("name", "가")))
                    .andExpect(header().string("Cache-Control", "no-cache, private"))
                    .andExpect(header().exists("ETag"));
            mvc.perform(as(who, get("/api/maps/" + mapId)))
                    .andExpect(jsonPath("$.role").value(who == Who.OWNER ? "owner" : "editor"));
        }
    }

    @ParameterizedTest
    @EnumSource(Who.class)
    void publicMap(Who who) throws Exception {
        visibility(Visibility.PUBLIC);
        boolean member = who == Who.OWNER || who == Who.EDITOR;
        int write = member ? 200 : who == Who.ANON ? 401 : 403;

        mvc.perform(as(who, get("/api/maps/" + mapId))).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(who == Who.OWNER ? "owner" : who == Who.EDITOR ? "editor"
                        : who == Who.ADMIN ? "admin" : "viewer"));
        mvc.perform(as(who, get("/api/snapshots/" + snapId))).andExpect(status().isOk());
        // 공개 관계도 사진은 비회원도 본다 (정책 2장). 공유 캐시에는 남기지 않고 볼 때마다 다시 묻는다.
        mvc.perform(as(who, get("/api/snapshots/" + snapId + "/photo").param("name", "가")))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-cache, private"));
        mvc.perform(as(who, op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"나\"}"))).andExpect(status().is(write));
        mvc.perform(as(who, json(put("/api/snapshots/" + snapId + "/photo").param("name", "가"), "x")
                .contentType("image/jpeg"))).andExpect(status().is(write));
        mvc.perform(as(who, op("{\"type\":\"position.clear\",\"snapshotId\":" + snapId + "}"))).andExpect(status().is(write));
        mvc.perform(as(who, get("/api/maps/" + mapId + "/ops"))).andExpect(status().is(write));
    }

    /** 작품 정보: 누구나 읽고, 이름·장르는 작품 주인과 공동작업자만 고친다. 운영자·다른 회원은 403, 비회원 401. */
    @ParameterizedTest
    @EnumSource(Who.class)
    void workInfoEditableByOwnerAndCollaborators(Who who) throws Exception {
        long workId = maps.findById(mapId).orElseThrow().getWork().getId();
        mvc.perform(as(who, get("/api/works/" + workId))).andExpect(status().isOk());
        // 작품 등록은 회원. 운영자 계정은 내용을 만들지 않는다 (2026-12-10 결정)
        mvc.perform(as(who, json(post("/api/works"), "{\"title\":\"새 작품\"}")))
                .andExpect(status().is(who == Who.ANON ? 401 : who == Who.ADMIN ? 403 : 201));
        boolean member = who == Who.OWNER || who == Who.EDITOR;
        mvc.perform(as(who, json(patch("/api/works/" + workId), "{\"genre\":\"무협\",\"title\":\"바뀜 " + who + "\"}")))
                .andExpect(status().is(member ? 200 : who == Who.ANON ? 401 : 403));
        mvc.perform(get("/api/works/" + workId)).andExpect(jsonPath("$.title").value(member ? "바뀜 " + who : "권한 시험"))
                .andExpect(member ? jsonPath("$.genre").value("무협") : jsonPath("$.genre").doesNotExist());
        mvc.perform(as(who, get("/api/works/" + workId + "/maps"))).andExpect(jsonPath("$.canEdit").value(member));
    }

    @ParameterizedTest
    @EnumSource(Who.class)
    void creatingMapNeedsLogin(Who who) throws Exception {
        long workId = maps.findById(mapId).orElseThrow().getWork().getId();
        mvc.perform(as(who, json(post("/api/maps"), "{\"workId\":" + workId + "}")))
                .andExpect(status().is(who == Who.ANON ? 401 : who == Who.ADMIN ? 403 : 201));
    }

    /**
     * 공개 철회 (정책 5장 "사진과 캐시"): 공개일 때도 사진은 private, no-cache라 공유 캐시에 남지 않는다.
     * 비공개로 돌리거나 신고로 내리면, 예전 ETag를 들고 와도 비회원·비멤버는 404 (권한 확인이 ETag 비교보다 먼저),
     * 멤버와 운영자(모두 볼 수 있음)는 같은 ETag로 304.
     */
    @org.junit.jupiter.api.Test
    void withdrawingPublicStopsPhotoAndCache() throws Exception {
        visibility(Visibility.PUBLIC);
        String etag = mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-cache, private"))
                .andReturn().getResponse().getHeader("ETag");
        // 공개인 동안은 비회원도 304
        mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가").header("If-None-Match", etag))
                .andExpect(status().isNotModified()).andExpect(header().string("Cache-Control", "no-cache, private"));

        visibility(Visibility.PRIVATE);
        for (Who who : new Who[]{Who.ANON, Who.STRANGER}) {
            mvc.perform(as(who, get("/api/snapshots/" + snapId + "/photo").param("name", "가").header("If-None-Match", etag)))
                    .andExpect(status().isNotFound()).andExpect(header().doesNotExist("ETag"));
            mvc.perform(as(who, get("/api/snapshots/" + snapId))).andExpect(status().isNotFound());
        }
        for (Who who : new Who[]{Who.OWNER, Who.EDITOR, Who.ADMIN}) {
            mvc.perform(as(who, get("/api/snapshots/" + snapId + "/photo").param("name", "가").header("If-None-Match", etag)))
                    .andExpect(status().isNotModified()).andExpect(header().string("Cache-Control", "no-cache, private"))
                    .andExpect(header().string("ETag", etag));
        }

        // 신고로 내림도 같다 (공개 상태로 남아 있어도 비공개처럼)
        visibility(Visibility.PUBLIC);
        tx.executeWithoutResult(s -> maps.getOrThrow(mapId).hide("시험"));
        mvc.perform(as(Who.ANON, get("/api/snapshots/" + snapId + "/photo").param("name", "가").header("If-None-Match", etag)))
                .andExpect(status().isNotFound());
        mvc.perform(as(Who.OWNER, get("/api/snapshots/" + snapId + "/photo").param("name", "가").header("If-None-Match", etag)))
                .andExpect(status().isNotModified()).andExpect(header().string("Cache-Control", "no-cache, private"));
    }

    /** 권한이 걸린 JSON(관계도·시점·brief·홈)은 no-store: 어디에도 저장하지 않는다. */
    @org.junit.jupiter.api.Test
    void permissionScopedJsonIsNotStored() throws Exception {
        visibility(Visibility.PUBLIC);
        for (String url : new String[]{"/api/maps/" + mapId, "/api/maps/" + mapId + "/brief", "/api/snapshots/" + snapId, "/api/home"}) {
            mvc.perform(get(url)).andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                    .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("public"))))
                    .andExpect(header().doesNotExist("ETag"));
        }
        mvc.perform(as(Who.OWNER, get("/api/snapshots/" + snapId))).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @org.junit.jupiter.api.Test
    void privatePhotoRevalidatesWithEtag() throws Exception {
        visibility(Visibility.PRIVATE);
        MockHttpSession s = login(owner);
        String etag = mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가").session(s))
                .andReturn().getResponse().getHeader("ETag");
        mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가").session(s).header("If-None-Match", etag))
                .andExpect(status().isNotModified());
        // 비공개로 바뀐 뒤에는 같은 ETag를 들고 와도 비회원은 404
        mvc.perform(get("/api/snapshots/" + snapId + "/photo").param("name", "가").header("If-None-Match", etag))
                .andExpect(status().isNotFound());
    }
}
