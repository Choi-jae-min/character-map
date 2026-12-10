package com.example.charactermap.live;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.MapMember;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Visibility;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * 실시간 연결 /ws/maps/{id} (정책 5장). 진짜 포트로 띄워 브라우저처럼 쿠키·Origin을 보낸다.
 * 누가 붙을 수 있는지, 저장 뒤 알림, 드래그 제한, 다시 붙을 때 놓친 연산, 권한이 바뀌면 끊기.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SocketTest extends ApiTest {
    private static final String ORIGIN = "http://localhost:5173";
    private static final AtomicInteger CID = new AtomicInteger();

    @LocalServerPort int port;
    @Autowired MemberRepository members;
    @Autowired TransactionTemplate tx;
    @Autowired JsonMapper jsonMapper;
    @Autowired Hub hub;

    final HttpClient http = HttpClient.newHttpClient();
    final List<Conn> open = new ArrayList<>();
    Account owner, editor, stranger;
    long mapId, snapId;

    @BeforeEach
    void setUp() {
        owner = member("owner");
        editor = member("editor");
        stranger = member("stranger");
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("실시간 시험")), owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            members.save(new MapMember(m, editor, 1));
            mapId = m.getId();
            snapId = m.getSnapshots().get(0).getId();
        });
    }

    @AfterEach
    void closeAll() {
        open.forEach(c -> c.ws.abort());
    }

    // ---- 브라우저 흉내 ----

    /** 쿠키를 직접 들고 다닌다 (시험 설정은 Secure 쿠키라 http에서 CookieManager가 안 보낸다). */
    class Browser {
        final Map<String, String> cookies = new LinkedHashMap<>();

        Browser login(Account a) throws Exception {
            return login(a.getUsername(), "password-123");
        }

        Browser login(String username, String password) throws Exception {
            return login("/api/auth/login", username, password);
        }

        Browser loginAdmin() throws Exception {
            return login("/api/auth/admin/login", "boss", "admin-pass-1234");
        }

        Browser login(String path, String username, String password) throws Exception {
            call("GET", "/api/auth/me", null);
            HttpResponse<String> r = call("POST", path,
                    "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
            assertThat(r.statusCode()).isEqualTo(200);
            return this;
        }

        HttpResponse<String> call(String method, String path, String body) throws Exception {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                    .header("Content-Type", "application/json");
            if (!cookies.isEmpty()) b.header("Cookie", cookieHeader());
            if (cookies.containsKey("XSRF-TOKEN")) b.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            for (String c : r.headers().allValues("set-cookie")) {
                String pair = c.split(";", 2)[0];
                int eq = pair.indexOf('=');
                String name = pair.substring(0, eq), value = pair.substring(eq + 1);
                if (value.isEmpty() || c.toLowerCase().contains("max-age=0")) cookies.remove(name);
                else cookies.put(name, value);
            }
            return r;
        }

        JsonNode op(String body) throws Exception {
            String full = "{\"clientOpId\":\"s" + CID.incrementAndGet() + "\"," + body.substring(1);
            HttpResponse<String> r = call("POST", "/api/maps/" + mapId + "/ops", full);
            assertThat(r.statusCode()).as(r.body()).isEqualTo(200);
            return jsonMapper.readTree(r.body());
        }

        String cookieHeader() {
            return String.join("; ", cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList());
        }

        Conn connect() throws Exception {
            return connect(ORIGIN, mapId);
        }

        Conn connect(String origin, long map) throws Exception {
            Conn c = new Conn();
            WebSocket.Builder b = http.newWebSocketBuilder();
            if (!cookies.isEmpty()) b.header("Cookie", cookieHeader());
            if (origin != null) b.header("Origin", origin);
            c.ws = b.buildAsync(URI.create("ws://localhost:" + port + "/ws/maps/" + map), c).get(5, TimeUnit.SECONDS);
            open.add(c);
            JsonNode ready = c.next("ready");
            assertThat(ready.path("me").asString()).isNotBlank();
            return c;
        }

        /** 붙지 못하면 응답 코드 */
        int refused(String origin, long map) throws Exception {
            try {
                connect(origin, map);
                return 101;
            } catch (ExecutionException e) {
                if (e.getCause() instanceof WebSocketHandshakeException h) return h.getResponse().statusCode();
                throw e;
            }
        }
    }

    static class Conn implements WebSocket.Listener {
        WebSocket ws;
        final BlockingQueue<JsonNode> inbox = new LinkedBlockingQueue<>();
        final CompletableFuture<Integer> closed = new CompletableFuture<>();
        private final StringBuilder part = new StringBuilder();
        private static final JsonMapper JSON = JsonMapper.builder().build();

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
            part.append(data);
            if (last) {
                inbox.add(JSON.readTree(part.toString()));
                part.setLength(0);
            }
            w.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
            closed.complete(code);
            return null;
        }

        @Override
        public void onError(WebSocket w, Throwable error) {
            closed.complete(-1);
        }

        void send(String text) {
            ws.sendText(text, true).join();
        }

        /** t가 맞는 다음 메시지 (다른 종류는 건너뜀) */
        JsonNode next(String t) throws InterruptedException {
            long end = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < end) {
                JsonNode m = inbox.poll(end - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
                if (m == null) break;
                if (m.path("t").asString().equals(t)) return m;
            }
            fail("메시지 " + t + "가 오지 않았어요");
            return null;
        }

        int closeCode() throws Exception {
            return closed.get(5, TimeUnit.SECONDS);
        }

        List<JsonNode> drain(String t, long waitMs) throws InterruptedException {
            List<JsonNode> out = new ArrayList<>();
            long end = System.currentTimeMillis() + waitMs;
            while (true) {
                long left = end - System.currentTimeMillis();
                if (left <= 0) break;
                JsonNode m = inbox.poll(left, TimeUnit.MILLISECONDS);
                if (m != null && m.path("t").asString().equals(t)) out.add(m);
            }
            return out;
        }
    }

    private void visibility(Visibility v) {
        tx.executeWithoutResult(s -> maps.getOrThrow(mapId).setVisibility(v));
    }

    // ---- 시험 ----

    @Test
    void onlyMembersWithRightOriginCanConnect() throws Exception {
        Browser anon = new Browser();
        anon.call("GET", "/api/auth/me", null);
        assertThat(anon.refused(ORIGIN, mapId)).isEqualTo(401);
        Browser s = new Browser().login(stranger);
        assertThat(s.refused(ORIGIN, mapId)).isEqualTo(404);
        // 전체 공개여도 보기만 하는 사람은 붙지 못한다
        visibility(Visibility.PUBLIC);
        assertThat(s.refused(ORIGIN, mapId)).isEqualTo(403);
        assertThat(anon.refused(ORIGIN, mapId)).isEqualTo(401);
        Browser o = new Browser().login(owner);
        assertThat(o.refused("https://evil.example", mapId)).isEqualTo(403);
        assertThat(new Browser().login(editor).refused(ORIGIN, mapId)).isEqualTo(101);
        assertThat(o.refused(ORIGIN, 999_999)).isEqualTo(404);
        assertThat(o.refused(ORIGIN, mapId)).isEqualTo(101);
    }

    /** 운영자도 멤버가 아니면 붙지 못한다: 모든 관계도를 볼 수는 있지만 고칠 수 없어서 403 (정책 5장 권한 표). */
    @Test
    void adminWhoIsNotMemberCannotConnect() throws Exception {
        Browser admin = new Browser().loginAdmin();
        assertThat(admin.refused(ORIGIN, mapId)).isEqualTo(403);
        visibility(Visibility.PUBLIC);
        assertThat(admin.refused(ORIGIN, mapId)).isEqualTo(403);
    }

    /** 운영자 계정이 작성자이거나 공동작업자여도 실시간 연결은 403 (운영자 역할이 먼저, 2026-12-10 결정). */
    @Test
    void adminWhoOwnsOrIsMemberCannotConnect() throws Exception {
        Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        long[] ids = new long[2];
        tx.executeWithoutResult(s -> {
            RelMap own = new RelMap(works.save(new Work("운영자 작성")), admin);
            own.addSnapshot("처음", "");
            maps.save(own);
            members.save(new MapMember(maps.getOrThrow(mapId), admin, 2));
            ids[0] = own.getId();
            ids[1] = mapId;
        });
        Browser b = new Browser().loginAdmin();
        assertThat(b.refused(ORIGIN, ids[0])).isEqualTo(403);
        assertThat(b.refused(ORIGIN, ids[1])).isEqualTo(403);
        assertThat(b.call("GET", "/api/maps/" + ids[1] + "/ops?after=0", null).statusCode()).isEqualTo(403);
    }

    /** 세션이 만료되면(7일, 서버가 지움) 그 세션의 연결이 4401로 끊기고 다시 붙지 못한다. */
    @Test
    void expiredSessionIsCutOff() throws Exception {
        Browser e1 = new Browser().login(editor), e2 = new Browser().login(editor);
        Conn c1 = e1.connect(), c2 = e2.connect();
        var tomcat = ((org.springframework.boot.tomcat.TomcatWebServer)
                ((org.springframework.boot.web.server.context.WebServerApplicationContext) ctx).getWebServer()).getTomcat();
        var context = (org.apache.catalina.Context) tomcat.getHost().findChildren()[0];
        context.getManager().findSession(e1.cookies.get("JSESSIONID")).expire();
        assertThat(c1.closeCode()).isEqualTo(4401);
        assertThat(e1.refused(ORIGIN, mapId)).isEqualTo(401);
        c2.send("{\"t\":\"ping\"}");
        c2.next("pong");
    }

    @Test
    void savedOpReachesEveryoneAfterCommit() throws Exception {
        Browser o = new Browser().login(owner), e = new Browser().login(editor);
        Conn oc = o.connect(), ec = e.connect();
        JsonNode who = ec.next("who");
        while (who.path("users").size() < 2) who = ec.next("who");
        assertThat(who.path("users").toString()).contains(owner.getUsername(), editor.getUsername());

        JsonNode res = o.op("{\"type\":\"relation.add\",\"snapshotId\":" + snapId + ",\"a\":\"가\",\"b\":\"나\",\"label\":\"친구\"}");
        JsonNode got = ec.next("op");
        assertThat(got).isEqualTo(res);
        assertThat(got.path("by").asString()).isEqualTo(owner.getUsername());
        // 보낸 사람도 같은 알림을 받는다 (seq 맞추기)
        assertThat(oc.next("op").path("seq").asLong()).isEqualTo(1);
        // 알림을 받은 때에는 이미 저장돼 있다
        assertThat(e.call("GET", "/api/snapshots/" + snapId, null).body()).contains("친구");
    }

    @Test
    void dragIsRelayedNotStoredAndLimited() throws Exception {
        Browser o = new Browser().login(owner), e = new Browser().login(editor);
        Conn oc = o.connect(), ec = e.connect();
        for (int i = 0; i < 60; i++) {
            ec.send("{\"t\":\"drag\",\"snapshotId\":" + snapId + ",\"id\":7,\"x\":" + i + ".123,\"y\":5}");
        }
        List<JsonNode> seen = oc.drain("drag", 1000);
        // 1초에 20개까지 (보내는 사이에 초가 바뀌면 두 칸)
        assertThat(seen.size()).isBetween(1, 2 * Peer.DRAG_PER_SECOND);
        assertThat(seen.get(0).path("by").asString()).isEqualTo(editor.getUsername());
        assertThat(seen.get(0).path("x").asDouble()).isEqualTo(0.1);
        assertThat(ec.drain("drag", 200)).isEmpty(); // 보낸 사람에게는 돌아오지 않는다
        // 이상한 값은 버린다
        ec.send("{\"t\":\"drag\",\"snapshotId\":" + snapId + ",\"id\":7,\"x\":\"NaN\",\"y\":5}");
        ec.send("not json");
        ec.send("{\"t\":\"ping\"}");
        ec.next("pong");
        // 저장하지 않으므로 관계도 version이 그대로다
        assertThat(maps.findById(mapId).orElseThrow().getVersion()).isZero();
    }

    @Test
    void reconnectGetsMissedOpsInOrder() throws Exception {
        Browser o = new Browser().login(owner), e = new Browser().login(editor);
        o.op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"가\"}");
        Conn ec = e.connect();
        ec.send("{\"t\":\"hello\",\"after\":0}");
        JsonNode first = ec.next("replay");
        assertThat(first.path("seq").asLong()).isEqualTo(1);
        long last = first.path("ops").get(0).path("seq").asLong();

        ec.ws.abort(); // 와이파이가 끊긴 것처럼
        o.op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"나\"}");
        o.op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"다\"}");

        Conn again = e.connect();
        again.send("{\"t\":\"hello\",\"after\":" + last + "}");
        JsonNode r = again.next("replay");
        assertThat(r.path("reload").asBoolean()).isFalse();
        assertThat(r.path("ops").findValuesAsString("type")).containsExactly("card.add", "card.add");
        assertThat(r.path("ops").get(0).path("seq").asLong()).isEqualTo(2);
        assertThat(r.path("ops").get(1).path("data").path("name").asString()).isEqualTo("다");
    }

    @Test
    void removedMemberIsCutOff() throws Exception {
        Browser o = new Browser().login(owner), e = new Browser().login(editor);
        Conn oc = o.connect(), ec = e.connect();
        assertThat(o.call("DELETE", "/api/maps/" + mapId + "/members/" + editor.getId(), null).statusCode()).isEqualTo(204);
        assertThat(ec.closeCode()).isEqualTo(4403);
        assertThat(e.refused(ORIGIN, mapId)).isEqualTo(404);
        assertThat(oc.ws.isOutputClosed()).isFalse();
    }

    /**
     * 역할별 실시간 연결과 다시 연결 (정책 5장, 2026-12-10): 작성자·공동작업자만 붙고 놓친 연산을 받는다.
     * 빠진 멤버는 열린 연결이 바로 끊기고, 같은 세션으로 다시 붙거나(hello) 놓친 연산·비공개 내용을 받을 수 없다.
     */
    @Test
    void socketAndReplayFollowRoles() throws Exception {
        Browser o = new Browser().login(owner), e = new Browser().login(editor), s = new Browser().login(stranger);
        Browser a = new Browser().loginAdmin(), anon = new Browser();
        o.op("{\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"가\"}");
        for (Visibility v : Visibility.values()) {
            visibility(v);
            boolean open = v == Visibility.PUBLIC;
            assertThat(o.refused(ORIGIN, mapId)).isEqualTo(101);
            assertThat(e.refused(ORIGIN, mapId)).isEqualTo(101);
            assertThat(s.refused(ORIGIN, mapId)).isEqualTo(open ? 403 : 404);
            assertThat(a.refused(ORIGIN, mapId)).isEqualTo(403);
            assertThat(anon.refused(ORIGIN, mapId)).isEqualTo(401);
            assertThat(e.call("GET", "/api/maps/" + mapId + "/ops?after=0", null).statusCode()).isEqualTo(200);
            assertThat(s.call("GET", "/api/maps/" + mapId + "/ops?after=0", null).statusCode()).isEqualTo(open ? 403 : 404);
            assertThat(a.call("GET", "/api/maps/" + mapId + "/ops?after=0", null).statusCode()).isEqualTo(403);
        }
        visibility(Visibility.PRIVATE);
        Conn ec = e.connect();
        ec.send("{\"t\":\"hello\",\"after\":0}");
        assertThat(ec.next("replay").path("ops").size()).isEqualTo(1);

        assertThat(o.call("DELETE", "/api/maps/" + mapId + "/members/" + editor.getId(), null).statusCode()).isEqualTo(204);
        assertThat(ec.closeCode()).isEqualTo(4403);
        assertThat(e.refused(ORIGIN, mapId)).isEqualTo(404);
        assertThat(e.call("GET", "/api/maps/" + mapId + "/ops?after=0", null).statusCode()).isEqualTo(404);
        assertThat(e.call("GET", "/api/maps/" + mapId, null).statusCode()).isEqualTo(404);
        assertThat(e.call("GET", "/api/snapshots/" + snapId, null).statusCode()).isEqualTo(404);
        assertThat(e.call("POST", "/api/maps/" + mapId + "/ops",
                "{\"clientOpId\":\"gone1\",\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"나\"}").statusCode()).isEqualTo(404);
        visibility(Visibility.PUBLIC);
        assertThat(e.refused(ORIGIN, mapId)).isEqualTo(403); // 공개여도 보기만
    }

    @Test
    void leavingCutsOff() throws Exception {
        Browser e = new Browser().login(editor);
        Conn ec = e.connect();
        assertThat(e.call("DELETE", "/api/maps/" + mapId + "/members/" + editor.getId(), null).statusCode()).isEqualTo(204);
        assertThat(ec.closeCode()).isEqualTo(4403);
    }

    @Test
    void goingPrivateKeepsMembers() throws Exception {
        visibility(Visibility.PUBLIC);
        Browser o = new Browser().login(owner);
        Conn ec = new Browser().login(editor).connect();
        assertThat(o.call("PATCH", "/api/maps/" + mapId, "{\"visibility\":\"private\"}").statusCode()).isEqualTo(200);
        ec.send("{\"t\":\"ping\"}");
        ec.next("pong");
    }

    @Test
    void deletingMapCutsEveryone() throws Exception {
        Browser o = new Browser().login(owner);
        Conn oc = o.connect(), ec = new Browser().login(editor).connect();
        assertThat(o.call("DELETE", "/api/maps/" + mapId, null).statusCode()).isEqualTo(204);
        assertThat(ec.closeCode()).isEqualTo(4404);
        assertThat(oc.closeCode()).isEqualTo(4404);
    }

    @Test
    void logoutCutsThatSessionOnly() throws Exception {
        Browser e1 = new Browser().login(editor), e2 = new Browser().login(editor);
        Conn c1 = e1.connect(), c2 = e2.connect();
        assertThat(e1.call("POST", "/api/auth/logout", null).statusCode()).isEqualTo(204);
        assertThat(c1.closeCode()).isEqualTo(4401);
        c2.send("{\"t\":\"ping\"}");
        c2.next("pong");
    }

    @Test
    void passwordResetCutsAllSessions() throws Exception {
        Browser e1 = new Browser().login(editor), e2 = new Browser().login(editor);
        Conn c1 = e1.connect(), c2 = e2.connect();
        Browser anon = new Browser();
        anon.call("GET", "/api/auth/me", null);
        assertThat(anon.call("POST", "/api/auth/forgot", "{\"email\":\"" + editor.getEmail() + "\"}").statusCode()).isEqualTo(202);
        String token = tokenFromMail(editor.getEmail());
        assertThat(anon.call("POST", "/api/auth/reset", "{\"token\":\"" + token + "\",\"password\":\"new-pass-word-9\"}").statusCode())
                .isEqualTo(204);
        assertThat(c1.closeCode()).isEqualTo(4401);
        assertThat(c2.closeCode()).isEqualTo(4401);
        // 예전 세션으로는 다시 못 붙는다
        assertThat(e1.refused(ORIGIN, mapId)).isEqualTo(401);
    }

    @Test
    void withdrawCutsTheUserAndTheirMaps() throws Exception {
        Browser o = new Browser().login(owner);
        Conn oc = o.connect(), ec = new Browser().login(editor).connect();
        assertThat(o.call("DELETE", "/api/account", "{\"password\":\"password-123\"}").statusCode()).isEqualTo(204);
        assertThat(oc.closeCode()).isIn(4401, 4404);
        assertThat(ec.closeCode()).isEqualTo(4404); // 작성자가 탈퇴하면 그 관계도도 지워진다
    }

    @Test
    void connectionsAreForgottenWhenClosed() throws Exception {
        int before = hub.count();
        Conn c = new Browser().login(owner).connect();
        assertThat(hub.count()).isEqualTo(before + 1);
        c.ws.sendClose(1000, "bye").join();
        long end = System.currentTimeMillis() + 3000;
        while (hub.count() != before && System.currentTimeMillis() < end) Thread.onSpinWait();
        assertThat(hub.count()).isEqualTo(before);
    }
}
