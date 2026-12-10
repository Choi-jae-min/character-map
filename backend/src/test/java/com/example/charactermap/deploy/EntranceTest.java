package com.example.charactermap.deploy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * dev 입구 잠금(basic_auth)은 기본으로 켜져 있다 (2026-12-10 순서 결정).
 * 표 이전 → 데이터 정리 → 운영자 확인이 끝난 뒤 Parameter Store DEV_ENTRANCE=open 일 때만 풀린다.
 * 합치기만 해서 잠금이 풀리지 않게 막는다. gradle 시험은 backend/에서 돌아서 저장소 뿌리는 한 칸 위다.
 */
class EntranceTest {
    private static Path root(String path) {
        return Path.of("..").resolve(path);
    }

    /** 주석(#)을 뺀 설정 줄만 */
    private static String code(String path) throws Exception {
        return Files.readString(root(path)).lines().map(l -> l.replaceFirst("#.*$", "")).filter(l -> !l.isBlank())
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    @Test
    void caddyImportsDevLockAndDeployAlwaysWritesIt() throws Exception {
        String caddy = code("deploy/caddy/Caddyfile");
        String devSite = caddy.substring(caddy.indexOf("{$DEV_HOST} {"));
        assertThat(devSite).contains("import /etc/caddy-generated/dev-auth.caddy");
        // 잠금 줄이 다른 handle보다 먼저 (모든 길에 걸리게)
        assertThat(devSite.indexOf("dev-auth.caddy")).isLessThan(devSite.indexOf("handle"));

        String deploy = code("deploy/deploy.sh");
        assertThat(deploy).contains("./dev-entrance.sh env/caddy/dev-auth.caddy")
                .doesNotContain("rm -f env/caddy/dev-auth.caddy");
        // 로컬 측정용 설정에도 같은 파일이 있어야 Caddy가 뜬다
        assertThat(Files.exists(root("docs/load/host/caddy/dev-auth.caddy"))).isTrue();
    }

    @Test
    void readmeDocumentsExplicitUnlock() throws Exception {
        String readme = Files.readString(root("deploy/README.md"));
        assertThat(readme).contains("## dev 입구 풀기", "/charactermap/dev/DEV_ENTRANCE", "--value open",
                "| `/charactermap/dev/BASIC_AUTH_USER`");
    }

    private record Run(int code, String out, String file) {}

    private static Run entrance(Path dir, Map<String, String> env) throws Exception {
        Path hash = dir.resolve("hash");
        Files.writeString(hash, "#!/usr/bin/env bash\necho '$2a$14$fakehash'\n");
        Files.setPosixFilePermissions(hash, PosixFilePermissions.fromString("rwx------"));
        Path out = dir.resolve("dev-auth.caddy");
        Files.deleteIfExists(out);
        ProcessBuilder pb = new ProcessBuilder("bash", root("deploy/dev-entrance.sh").toAbsolutePath().toString(), out.toString())
                .redirectErrorStream(true);
        pb.environment().remove("DEV_ENTRANCE");
        pb.environment().remove("BASIC_AUTH_USER");
        pb.environment().remove("BASIC_AUTH_PASSWORD");
        pb.environment().put("HASH_CMD", hash.toString());
        pb.environment().putAll(env);
        Process p = pb.start();
        assertThat(p.waitFor(30, TimeUnit.SECONDS)).isTrue();
        String file = Files.exists(out) ? Files.readString(out) : null;
        return new Run(p.exitValue(), new String(p.getInputStream().readAllBytes()), file);
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void lockedUnlessExplicitlyOpen(@TempDir Path dir) throws Exception {
        Map<String, String> auth = Map.of("BASIC_AUTH_USER", "dev", "BASIC_AUTH_PASSWORD", "secret-pass-1");

        Run byDefault = entrance(dir, auth); // DEV_ENTRANCE 없음
        assertThat(byDefault.code()).as(byDefault.out()).isZero();
        assertThat(byDefault.file()).contains("basic_auth {", "dev $2a$14$fakehash").doesNotContain("secret-pass-1");
        assertThat(byDefault.out()).contains("잠금").doesNotContain("secret-pass-1");

        for (String typo : new String[]{"Open", "opened", "true", "1", ""}) {
            var env = new java.util.HashMap<>(auth);
            env.put("DEV_ENTRANCE", typo);
            assertThat(entrance(dir, env).file()).as(typo).contains("basic_auth {");
        }

        // 잠가야 하는데 잠금 비밀번호가 없으면 배포를 멈춘다 (열린 채로 지나가지 않게)
        Run missing = entrance(dir, Map.of());
        assertThat(missing.code()).isNotZero();
        assertThat(missing.file()).isNull();

        var open = new java.util.HashMap<>(auth);
        open.put("DEV_ENTRANCE", "open");
        Run opened = entrance(dir, open);
        assertThat(opened.code()).isZero();
        assertThat(opened.file()).doesNotContain("basic_auth");
        assertThat(opened.out()).contains("열림");
    }
}
