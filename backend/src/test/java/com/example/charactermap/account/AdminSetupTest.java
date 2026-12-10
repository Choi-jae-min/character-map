package com.example.charactermap.account;

import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.security.AdminSetup;
import com.example.charactermap.mail.LogMailer;
import com.example.charactermap.mail.Mail;
import com.example.charactermap.service.AccountService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 운영자 계정 준비는 몇 번을 돌려도 운영자가 하나다. 없으면 하나 만들고, 다른 회원의 아이디·이메일은 가로채지 않는다.
 * 이미 있는 운영자 계정의 비밀번호는 재시작·백업 되살리기 뒤에도 그대로다. 환경 변수 값으로 바꾸는 건 명시적 실행뿐이다.
 * 다른 시험과 섞이지 않게 따로 된 메모리 DB를 쓴다 (예시 데이터도 끔).
 */
@SpringBootTest(properties = {"app.sample-data=false", "spring.datasource.url=jdbc:h2:mem:adminsetup;DB_CLOSE_DELAY=-1"})
class AdminSetupTest {
    @Autowired AccountRepository accounts;
    @Autowired PasswordEncoder encoder;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate db;
    @Autowired AccountService accountService;
    @Autowired LogMailer mailer;

    private void run(String username, String password, String email) {
        tx.executeWithoutResult(s -> setup(username, password, email).run(new DefaultApplicationArguments()));
    }

    private AdminSetup setup(String username, String password, String email) {
        return new AdminSetup(accounts, encoder, username, password, email);
    }

    private Account admin() {
        return accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
    }

    /** 운영자가 "비밀번호 찾기" 메일로 비밀번호를 새로 정한다 (실제 재설정 길). */
    private void resetByMail(String newPassword) {
        String to = admin().getEmail();
        accountService.forgot(to, "10.1.1." + System.nanoTime() % 200);
        Mail m = mailer.recent().stream().filter(x -> x.to().equals(to)).findFirst().orElseThrow();
        Matcher mt = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(m.text());
        assertThat(mt.find()).isTrue();
        accountService.reset(mt.group(1), newPassword);
    }

    @Test
    void restartKeepsResetPassword() {
        resetByMail("reset-pass-9876");
        String hash = admin().getPasswordHash();
        String name = admin().getUsername(), mail = admin().getEmail();
        // 다시 켜기: 환경 변수에는 예전 비밀번호와 다른 아이디·이메일이 있어도 건드리지 않는다
        run("boss", "admin-pass-1234", "boss@example.com");
        run("renamed_boss", "another-pass-1", "new@example.com");
        Account a = admin();
        assertThat(a.getPasswordHash()).isEqualTo(hash);
        assertThat(encoder.matches("reset-pass-9876", a.getPasswordHash())).isTrue();
        assertThat(encoder.matches("admin-pass-1234", a.getPasswordHash())).isFalse();
        assertThat(a.getUsername()).isEqualTo(name);
        assertThat(a.getEmail()).isEqualTo(mail);
        // 바꾸기 인자로 켠 실행이라도 AdminSetup 자체는 아무것도 하지 않는다 (AdminRotation 몫)
        tx.executeWithoutResult(s -> setup("boss", "admin-pass-1234", "").run(new DefaultApplicationArguments("--" + AdminSetup.ROTATE)));
        assertThat(admin().getPasswordHash()).isEqualTo(hash);
    }

    @Test
    void backupRestoreThenRestartKeepsResetPassword(@TempDir Path dir) {
        resetByMail("reset-pass-5555");
        String hash = admin().getPasswordHash();
        String backup = dir.resolve("backup.sql").toString().replace('\\', '/');
        db.execute("SCRIPT TO '" + backup + "'");
        // 사고: DB가 통째로 날아감 → 백업에서 되살림
        db.execute("DROP ALL OBJECTS");
        db.execute("RUNSCRIPT FROM '" + backup + "'");
        assertThat(admin().getPasswordHash()).isEqualTo(hash);
        // 되살린 뒤 다시 켜기: 환경 변수 비밀번호로 덮어쓰지 않는다
        run("boss", "admin-pass-1234", "boss@example.com");
        assertThat(admins()).isEqualTo(1);
        assertThat(encoder.matches("reset-pass-5555", admin().getPasswordHash())).isTrue();
        assertThat(encoder.matches("admin-pass-1234", admin().getPasswordHash())).isFalse();
    }

    @Test
    void rotationIsExplicitAndOnlyChangesPassword() {
        Account before = admin();
        assertThat((boolean) tx.execute(s -> setup("boss", "rotated-pass-42", "x@example.com").rotatePassword())).isTrue();
        Account after = admin();
        assertThat(encoder.matches("rotated-pass-42", after.getPasswordHash())).isTrue();
        assertThat(after.getUsername()).isEqualTo(before.getUsername());
        assertThat(after.getEmail()).isEqualTo(before.getEmail());
        // 짧은 값·빈 값이면 바꾸지 않는다
        assertThat((boolean) tx.execute(s -> setup("boss", "short", "").rotatePassword())).isFalse();
        assertThat((boolean) tx.execute(s -> setup("boss", "", "").rotatePassword())).isFalse();
        assertThat(encoder.matches("rotated-pass-42", admin().getPasswordHash())).isTrue();
        // 되돌려 둔다 (다른 시험이 시험 설정 비밀번호를 쓴다)
        tx.executeWithoutResult(s -> setup("boss", "admin-pass-1234", "").rotatePassword());
    }

    @Test
    void existingAdminWithoutPasswordIsFilledOnce() {
        // V2가 만든 운영자 줄처럼 비밀번호가 아직 없는 경우: 처음 준비로 채운다
        db.update("UPDATE account SET password_hash = NULL WHERE role = 'ADMIN'");
        run("boss", "admin-pass-1234", "boss@example.com");
        assertThat(encoder.matches("admin-pass-1234", admin().getPasswordHash())).isTrue();
        String hash = admin().getPasswordHash();
        run("boss", "different-pass-1", "boss@example.com");
        assertThat(admin().getPasswordHash()).isEqualTo(hash);
    }

    private long admins() {
        return db.queryForObject("SELECT COUNT(*) FROM account WHERE role = 'ADMIN'", Long.class);
    }

    @Test
    void idempotentAndCreatesWhenMissing() {
        // 시작할 때 이미 한 번 돌았다 (시험 설정 boss)
        assertThat(admins()).isEqualTo(1);
        run("boss", "admin-pass-1234", "boss@example.com");
        run("boss", "admin-pass-1234", "boss@example.com");
        assertThat(admins()).isEqualTo(1);

        // 운영자 계정이 없는 DB (예: 손으로 지운 경우) → 하나만 만든다
        db.update("DELETE FROM account WHERE role = 'ADMIN'");
        run("boss2", "admin-pass-5678", "boss2@example.com");
        run("boss2", "admin-pass-5678", "boss2@example.com");
        assertThat(admins()).isEqualTo(1);
        Account a = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        assertThat(a.getUsername()).isEqualTo("boss2");
        assertThat(a.isVerified()).isTrue();
        assertThat(encoder.matches("admin-pass-5678", a.getPasswordHash())).isTrue();
        assertThat(a.getPasswordHash()).doesNotContain("admin-pass-5678");
    }

    @Test
    void doesNotHijackAnotherMember() {
        Account m = Account.signUp("someone_else", "someone@example.com", encoder.encode("password-123"), "2026-12-09-draft");
        m.verifyEmail();
        long memberId = accounts.save(m).getId();
        run("someone_else", "admin-pass-1234", "someone@example.com");
        Account member = accounts.findById(memberId).orElseThrow();
        assertThat(member.getRole()).isEqualTo(Account.Role.USER);
        assertThat(encoder.matches("password-123", member.getPasswordHash())).isTrue();
        Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        assertThat(admin.getUsername()).isNotEqualTo("someone_else");
        assertThat(admin.getEmail()).isNotEqualTo("someone@example.com");
        assertThat(admins()).isEqualTo(1);
    }

    @Test
    void noPasswordMeansNoChange() {
        Account before = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        run("other_name", "", "x@example.com");
        run("other_name", "short", "x@example.com");
        Account after = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        assertThat(after.getUsername()).isEqualTo(before.getUsername());
        assertThat(after.getPasswordHash()).isEqualTo(before.getPasswordHash());
    }
}
