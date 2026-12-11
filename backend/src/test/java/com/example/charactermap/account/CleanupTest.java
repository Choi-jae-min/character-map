package com.example.charactermap.account;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.Account.Role;
import com.example.charactermap.domain.AccountToken;
import com.example.charactermap.domain.AccountToken.Kind;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.repository.TokenRepository;
import com.example.charactermap.service.AccountCleanup;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** 하루 정리: 7일 넘게 인증 안 한 회원과 지난 토큰만 지운다. */
class CleanupTest extends ApiTest {
    @Autowired AccountCleanup cleanup;
    @Autowired TokenRepository tokens;
    @Autowired JdbcTemplate db;

    @Test
    void removesOldUnverifiedOnly() {
        Account old = pending("old");
        Account fresh = pending("fresh");
        Account verified = member("kept");
        Account admin = accounts.save(new Account("adm_" + UUID.randomUUID().toString().substring(0, 8), Role.ADMIN));
        Account owner = pending("owner");
        maps.save(new RelMap(works.save(new Work("정리 시험", null)), owner)); // 혹시 가진 게 있으면 남긴다
        token(old, LocalDateTime.now().plusHours(1), false);
        for (Account a : new Account[]{old, verified, admin, owner}) age(a, 8);
        age(fresh, 6);

        cleanup.run();

        assertThat(accounts.findById(old.getId())).isEmpty();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM account_token WHERE account_id = ?", Long.class, old.getId())).isZero();
        assertThat(accounts.findById(fresh.getId())).isPresent();
        assertThat(accounts.findById(verified.getId())).isPresent();
        assertThat(accounts.findById(admin.getId())).isPresent();
        assertThat(accounts.findById(owner.getId())).isPresent();
    }

    @Test
    void removesStaleTokens() {
        Account a = member("tok");
        String expired = token(a, LocalDateTime.now().minusDays(2), false);
        String used = token(a, LocalDateTime.now().plusHours(1), true);
        String live = token(a, LocalDateTime.now().plusHours(1), false);
        db.update("UPDATE account_token SET used_at = ? WHERE token_hash = ?", LocalDateTime.now().minusDays(2), used);

        cleanup.run();

        assertThat(tokens.findByTokenHashAndKind(expired, Kind.VERIFY)).isEmpty();
        assertThat(tokens.findByTokenHashAndKind(used, Kind.VERIFY)).isEmpty();
        assertThat(tokens.findByTokenHashAndKind(live, Kind.VERIFY)).isPresent();
    }

    private Account pending(String prefix) {
        String name = (prefix + "_" + UUID.randomUUID().toString().substring(0, 8)).toLowerCase();
        return accounts.save(Account.signUp(name, name + "@example.com", "x", "2026-12-09-draft"));
    }

    private void age(Account a, int days) {
        db.update("UPDATE account SET created_at = ? WHERE id = ?", LocalDateTime.now().minusDays(days), a.getId());
    }

    private String token(Account a, LocalDateTime expires, boolean used) {
        AccountToken t = new AccountToken(a, Kind.VERIFY, UUID.randomUUID().toString().replace("-", ""), expires);
        if (used) t.use();
        return tokens.save(t).getTokenHash();
    }
}
