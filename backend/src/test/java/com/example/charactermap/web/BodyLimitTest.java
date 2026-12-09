package com.example.charactermap.web;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 요청 본문 크기 상한 (BodyLimit, docs/load/body-limit.md). 진짜 포트(Tomcat)로 띄워서 본다.
 * 사진은 raw body 2,000,000바이트까지 (경계 포함 통과), 그 밖의 API는 64KiB.
 * Content-Length가 크면 본문을 보내지 않아도 바로 413, chunked는 읽다가 상한에서 멈추고 413.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BodyLimitTest extends ApiTest {
    @LocalServerPort int port;
    @Autowired TransactionTemplate tx;

    final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    final Map<String, String> cookies = new LinkedHashMap<>();
    Account owner;
    long mapId, snapId;

    @BeforeEach
    void setUp() throws Exception {
        owner = member("limit");
        tx.executeWithoutResult(s -> {
            RelMap m = new RelMap(works.save(new Work("본문 크기")), owner);
            m.addSnapshot("처음", "");
            maps.save(m);
            mapId = m.getId();
            snapId = m.getSnapshots().get(0).getId();
        });
        send("GET", "/api/auth/me", "application/json", HttpRequest.BodyPublishers.noBody());
        var r = send("POST", "/api/auth/login", "application/json",
                HttpRequest.BodyPublishers.ofString("{\"username\":\"" + owner.getUsername() + "\",\"password\":\"password-123\"}"));
        assertThat(r.statusCode()).isEqualTo(200);
    }

    HttpResponse<byte[]> send(String method, String path, String type, HttpRequest.BodyPublisher body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).method(method, body)
                .header("Content-Type", type);
        if (!cookies.isEmpty()) b.header("Cookie", cookieHeader());
        if (cookies.containsKey("XSRF-TOKEN")) b.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        HttpResponse<byte[]> r = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        for (String c : r.headers().allValues("set-cookie")) {
            String pair = c.split(";", 2)[0];
            int eq = pair.indexOf('=');
            if (pair.substring(eq + 1).isEmpty() || c.toLowerCase().contains("max-age=0")) cookies.remove(pair.substring(0, eq));
            else cookies.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return r;
    }

    String cookieHeader() {
        return String.join("; ", cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList());
    }

    String photoPath() { return "/api/snapshots/" + snapId + "/photo?name=%EA%B0%80"; }

    static byte[] bytes(int n) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) b[i] = (byte) (i * 31);
        return b;
    }

    /** 브라우저처럼 Content-Length를 붙여 2,000,000바이트(경계) → 200, 받아 보면 같은 바이트. */
    @Test
    void photoAtLimitPasses() throws Exception {
        byte[] body = bytes(BodyLimit.PHOTO_MAX);
        var r = send("PUT", photoPath(), "image/jpeg", HttpRequest.BodyPublishers.ofByteArray(body));
        assertThat(r.statusCode()).as(new String(r.body(), StandardCharsets.UTF_8)).isEqualTo(200);
        var got = send("GET", photoPath(), "application/json", HttpRequest.BodyPublishers.noBody());
        assertThat(got.statusCode()).isEqualTo(200);
        assertThat(got.body()).isEqualTo(body);
    }

    /** Content-Length 없이(chunked) 2,000,000바이트 → 200. */
    @Test
    void chunkedPhotoAtLimitPasses() throws Exception {
        byte[] body = bytes(BodyLimit.PHOTO_MAX);
        var r = send("PUT", photoPath(), "image/jpeg", HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(body)));
        assertThat(r.statusCode()).as(new String(r.body(), StandardCharsets.UTF_8)).isEqualTo(200);
    }

    /** 1바이트 넘으면 413 (Content-Length로 먼저 거절). */
    @Test
    void photoOneByteOverIsRejected() throws Exception {
        String res = raw("PUT", photoPath(), "image/jpeg", BodyLimit.PHOTO_MAX + 1, null);
        assertThat(res).startsWith("HTTP/1.1 413").contains("TOO_LARGE");
    }

    /** 본문을 한 바이트도 보내지 않아도 Content-Length만 보고 413. 로그인하지 않은 요청도 (보안 필터보다 먼저). */
    @Test
    void hugeContentLengthRejectedBeforeReading() throws Exception {
        long t0 = System.nanoTime();
        String res = raw("PUT", photoPath(), "image/jpeg", 500_000_000L, null);
        assertThat(res).startsWith("HTTP/1.1 413").containsIgnoringCase("connection: close");
        assertThat((System.nanoTime() - t0) / 1_000_000).as("ms").isLessThan(3000);
        assertThat(raw("POST", "/api/maps/" + mapId + "/ops", "application/json", 10_000_000L, null)).startsWith("HTTP/1.1 413");
    }

    /** chunked로 상한을 넘기면 읽다가 멈추고 413. */
    @Test
    void chunkedOverLimitRejected() throws Exception {
        String res = raw("PUT", photoPath(), "image/jpeg", -1, bytes(BodyLimit.PHOTO_MAX + 10));
        assertThat(res).startsWith("HTTP/1.1 413").contains("TOO_LARGE");
        String json = "{\"clientOpId\":\"x\",\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"" + "가".repeat(30_000) + "\"}";
        res = raw("POST", "/api/maps/" + mapId + "/ops", "application/json", -1, json.getBytes(StandardCharsets.UTF_8));
        assertThat(res).startsWith("HTTP/1.1 413").contains("TOO_LARGE");
    }

    /** 가장 큰 정상 JSON: 인물 설명 2000자(한글, UTF-8 6000바이트) 연산 → 64KiB 안이라 통과. */
    @Test
    void largestNormalOpPasses() throws Exception {
        var add = send("POST", "/api/maps/" + mapId + "/ops", "application/json", HttpRequest.BodyPublishers.ofString(
                "{\"clientOpId\":\"big1\",\"type\":\"card.add\",\"snapshotId\":" + snapId + ",\"name\":\"가\"}"));
        assertThat(add.statusCode()).isEqualTo(200);
        String body = new String(add.body(), StandardCharsets.UTF_8);
        String id = body.replaceAll("(?s).*\"id\":(\\d+).*", "$1");
        String op = "{\"clientOpId\":\"big2\",\"type\":\"card.update\",\"id\":" + id + ",\"rev\":1,\"description\":\""
                + "설".repeat(2000) + "\",\"badges\":\"" + "뱃".repeat(200) + "\"}";
        assertThat(op.getBytes(StandardCharsets.UTF_8).length).isBetween(6_000, BodyLimit.API_MAX);
        var r = send("POST", "/api/maps/" + mapId + "/ops", "application/json", HttpRequest.BodyPublishers.ofString(op));
        assertThat(r.statusCode()).as(new String(r.body(), StandardCharsets.UTF_8)).isNotEqualTo(413);
    }

    /**
     * 소켓으로 직접 보낸다. contentLength >= 0이면 그 값을 Content-Length로 적고 body(없으면 보내지 않음),
     * -1이면 chunked로 body를 보낸다. 응답 머리와 본문 앞부분을 돌려준다.
     */
    String raw(String method, String path, String type, long contentLength, byte[] body) throws IOException {
        try (Socket s = new Socket("localhost", port)) {
            s.setSoTimeout(5000);
            OutputStream out = s.getOutputStream();
            StringBuilder h = new StringBuilder(method + " " + path + " HTTP/1.1\r\nHost: localhost\r\nContent-Type: " + type + "\r\n");
            if (!cookies.isEmpty()) h.append("Cookie: ").append(cookieHeader()).append("\r\n");
            if (cookies.containsKey("XSRF-TOKEN")) h.append("X-XSRF-TOKEN: ").append(cookies.get("XSRF-TOKEN")).append("\r\n");
            h.append(contentLength >= 0 ? "Content-Length: " + contentLength + "\r\n" : "Transfer-Encoding: chunked\r\n");
            h.append("\r\n");
            out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
            try {
                if (body != null && contentLength >= 0) out.write(body);
                else if (body != null) {
                    for (int off = 0; off < body.length; off += 65_536) {
                        int n = Math.min(65_536, body.length - off);
                        out.write((Integer.toHexString(n) + "\r\n").getBytes(StandardCharsets.ISO_8859_1));
                        out.write(body, off, n);
                        out.write("\r\n".getBytes(StandardCharsets.ISO_8859_1));
                    }
                    out.write("0\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
                }
                out.flush();
            } catch (IOException closed) {
                // 서버가 413을 보내고 닫았다. 응답은 아래에서 읽는다.
            }
            InputStream in = s.getInputStream();
            ByteArrayOutputStream got = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    got.write(buf, 0, n);
                    String sofar = got.toString(StandardCharsets.UTF_8);
                    if (sofar.contains("\r\n\r\n") && sofar.trim().endsWith("}")) break;
                }
            } catch (IOException timeoutOrReset) {
                // 읽은 데까지
            }
            return got.toString(StandardCharsets.UTF_8);
        }
    }
}
