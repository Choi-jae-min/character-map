package com.example.charactermap.account;

import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.security.AdminSetup;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 운영자 계정 준비는 몇 번을 돌려도 운영자가 하나다. 없으면 하나 만들고, 다른 회원의 아이디·이메일은 가로채지 않는다.
 * 다른 시험과 섞이지 않게 따로 된 메모리 DB를 쓴다 (예시 데이터도 끔).
 */
@SpringBootTest(properties = {"app.sample-data=false", "spring.datasource.url=jdbc:h2:mem:adminsetup;DB_CLOSE_DELAY=-1"})
class AdminSetupTest {
    @Autowired AccountRepository accounts;
    @Autowired PasswordEncoder encoder;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate db;

    private void run(String username, String password, String email) {
        tx.executeWithoutResult(s -> new AdminSetup(accounts, encoder, username, password, email).run(null));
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
