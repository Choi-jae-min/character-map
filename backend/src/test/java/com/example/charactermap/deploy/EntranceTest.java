package com.example.charactermap.deploy;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 사이트 입구에 브라우저 비밀번호(basic_auth)를 두지 않는다 (2026-12-11 주인 결정).
 * 켜고 끄는 값도 없고, 배포가 BASIC_AUTH_* 값을 읽거나 요구하지 않는다.
 * 예전 배포가 서버에 남긴 dev-auth.caddy는 어떤 Caddyfile도 읽지 않아서 효과가 없다.
 * gradle 시험은 backend/에서 돌아서 저장소 뿌리는 한 칸 위다.
 */
class EntranceTest {
    private static Path root(String path) {
        return Path.of("..").resolve(path);
    }

    /** 주석(#)을 뺀 설정 줄만 */
    private static String code(String path) throws Exception {
        return Files.readString(root(path)).lines().map(l -> l.replaceFirst("#.*$", "")).filter(l -> !l.isBlank())
                .collect(Collectors.joining("\n"));
    }

    @Test
    void caddyConfigsHaveNoBasicAuth() throws Exception {
        for (String path : new String[]{"deploy/caddy/Caddyfile", "frontend/Caddyfile"}) {
            assertThat(code(path)).as(path).doesNotContain("basic_auth", "basicauth", "dev-auth");
        }
        // 본문 상한과 WebSocket 길은 그대로
        String caddy = code("deploy/caddy/Caddyfile");
        assertThat(caddy).contains("import body_limits", "handle /ws/* {");
    }

    @Test
    void deployNeitherWritesNorRequiresEntranceLock() throws Exception {
        String deploy = code("deploy/deploy.sh");
        assertThat(deploy).doesNotContain("basic_auth", "BASIC_AUTH", "DEV_ENTRANCE", "dev-entrance", "dev-auth");
        assertThat(Files.exists(root("deploy/dev-entrance.sh"))).isFalse();
        assertThat(Files.exists(root("docs/load/host/caddy/dev-auth.caddy"))).isFalse();
    }
}
