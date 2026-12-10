package com.example.charactermap.deploy;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 사이트 입구에 브라우저 비밀번호(basic_auth)를 두지 않는다 (정책 5장, 2026-12-10 결정).
 * 공개 관계도는 비회원도 보고, 권한은 백엔드가 요청마다 정한다. 앞단 설정이 다시 잠그지 않게 막는다.
 * gradle 시험은 backend/에서 돌아서 저장소 뿌리는 한 칸 위다.
 */
class EntranceTest {
    private static String read(String path) throws Exception {
        return Files.readString(Path.of("..").resolve(path));
    }

    /** 주석(#)을 뺀 설정 줄만 */
    private static String code(String path) throws Exception {
        return read(path).lines().map(l -> l.replaceFirst("#.*$", "")).filter(l -> !l.isBlank())
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    @Test
    void caddyHasNoBasicAuth() throws Exception {
        for (String f : new String[]{"deploy/caddy/Caddyfile", "frontend/Caddyfile", "docs/load/host/caddy/prod-site.caddy"}) {
            String s = code(f);
            assertThat(s).as(f).doesNotContain("basic_auth").doesNotContain("basicauth").doesNotContain("dev-auth.caddy");
        }
    }

    @Test
    void deployScriptDoesNotGenerateBasicAuth() throws Exception {
        String s = code("deploy/deploy.sh");
        assertThat(s).doesNotContain("basic_auth {").doesNotContain("hash-password").doesNotContain("BASIC_AUTH_PASSWORD")
                .doesNotContain("> env/caddy/dev-auth.caddy");
        // Parameter Store 표에 입구 비밀번호 줄이 다시 생기지 않게
        assertThat(read("deploy/README.md")).doesNotContain("| `/charactermap/dev/BASIC_AUTH");
    }
}
