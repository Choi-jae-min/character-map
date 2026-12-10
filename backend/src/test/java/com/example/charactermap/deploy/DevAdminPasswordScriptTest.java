package com.example.charactermap.deploy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * deploy/tools/dev-admin-password.sh를 가짜 aws로 돌려 본다 (리눅스 CI에서).
 * - 없을 때만 SecureString으로 넣고(--no-overwrite), 있으면 아무것도 바꾸지 않는다.
 * - 값은 file://로만 넘기고 명령줄·출력에 나오지 않으며, 임시 파일은 지운다. 값은 영문·숫자 32자.
 * - dev가 아니면 멈춘다.
 */
@EnabledOnOs({OS.LINUX, OS.MAC})
class DevAdminPasswordScriptTest {
    private static final String FAKE = """
            #!/usr/bin/env bash
            echo "CALL $*" >> "$FAKE_LOG"
            case "$2" in
              get-parameter) [[ -f "$FAKE_STATE" ]] && { echo "/charactermap/dev/ADMIN_PASSWORD"; exit 0; }
                echo "An error occurred (ParameterNotFound) when calling the GetParameter operation:" >&2; exit 254 ;;
              put-parameter)
                for a in "$@"; do if [[ "$a" == file://* ]]; then v="$(cat "${a#file://}")"
                  [[ "$v" =~ ^[A-Za-z0-9]{32}$ ]] && echo "VALUE ok" >> "$FAKE_LOG" || echo "VALUE bad" >> "$FAKE_LOG"
                  printf '%s' "$v" > "$FAKE_STATE"; fi; done; echo 1 ;;
            esac
            """;

    private record Run(int code, String out) {}

    private Run run(Path dir, String arg) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("bash", Path.of("../deploy/tools/dev-admin-password.sh").toAbsolutePath().toString(), arg)
                .redirectErrorStream(true);
        pb.environment().put("AWS_CLI", dir.resolve("aws").toString());
        pb.environment().put("SECURE_TMP", dir.resolve("shm").toString());
        pb.environment().put("FAKE_LOG", dir.resolve("log").toString());
        pb.environment().put("FAKE_STATE", dir.resolve("state").toString());
        Process p = pb.start();
        assertThat(p.waitFor(30, TimeUnit.SECONDS)).isTrue();
        return new Run(p.exitValue(), new String(p.getInputStream().readAllBytes()));
    }

    @Test
    void putsOnceWithoutLeakingTheValue(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("aws"), FAKE);
        Files.setPosixFilePermissions(dir.resolve("aws"), PosixFilePermissions.fromString("rwx------"));
        Files.createDirectory(dir.resolve("shm"));

        Run first = run(dir, "dev");
        assertThat(first.code()).as(first.out()).isZero();
        String secret = Files.readString(dir.resolve("state"));
        assertThat(secret).matches("[A-Za-z0-9]{32}");
        String log = Files.readString(dir.resolve("log"));
        assertThat(log).contains("put-parameter", "--type SecureString", "--no-overwrite", "file://", "VALUE ok")
                .doesNotContain(secret).doesNotContain("--with-decryption");
        assertThat(first.out()).doesNotContain(secret);
        try (var left = Files.list(dir.resolve("shm"))) {
            assertThat(left).isEmpty();
        }

        Run again = run(dir, "dev");
        assertThat(again.code()).isZero();
        assertThat(again.out()).contains("이미 있어요");
        assertThat(Files.readString(dir.resolve("state"))).isEqualTo(secret);
        assertThat(Files.readString(dir.resolve("log")).split("put-parameter", -1)).hasSize(2); // 한 번만

        assertThat(run(dir, "prod").code()).isNotZero();
    }
}
