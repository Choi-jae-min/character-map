package com.example.charactermap.account;

import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.AccountToken;
import com.example.charactermap.repository.TokenRepository;
import com.example.charactermap.security.Tokens;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 계정 기능 시험 (정책 13~15장): 가입·인증 토큰, 로그인, 재설정 뒤 세션, CSRF, 요청 제한. */
class AuthTest extends ApiTest {
    @Autowired TokenRepository tokens;
    @Autowired JdbcTemplate db;

    private String signUpBody(String name, String email) {
        return "{\"username\":\"" + name + "\",\"password\":\"password-123\",\"email\":\"" + email
                + "\",\"ageConfirmed\":true,\"termsAgreed\":true,\"termsVersion\":\"2026-12-09-draft\"}";
    }

    @Test
    void signUpVerifyTokenIsHashedOneTimeAndRequiredForLogin() throws Exception {
        mvc.perform(json(post("/api/auth/signup"), signUpBody("new_user", "New@Example.com")).with(csrf()).with(ip("10.1.0.1")))
                .andExpect(status().isCreated());
        Account a = accounts.findByUsername("new_user").orElseThrow();
        assertThat(a.getEmail()).isEqualTo("new@example.com");
        assertThat(a.isAgeConfirmed()).isTrue();
        assertThat(a.getTermsVersion()).isEqualTo("2026-12-09-draft");
        assertThat(a.getPasswordHash()).startsWith("{bcrypt}$2");

        String token = tokenFromMail("new@example.com");
        // 원문은 DB에 없고 SHA-256 해시만 있다
        assertThat(db.queryForObject("SELECT COUNT(*) FROM account_token WHERE token_hash = ?", Long.class, token)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM account_token WHERE token_hash = ?", Long.class, Tokens.hash(token))).isOne();

        // 인증 전 로그인은 403 EMAIL_UNVERIFIED
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"new_user\",\"password\":\"password-123\"}").with(csrf()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("EMAIL_UNVERIFIED"));

        mvc.perform(json(post("/api/auth/verify"), "{\"token\":\"" + token + "\"}").with(csrf())).andExpect(status().isNoContent());
        // 한 번만 쓸 수 있다
        mvc.perform(json(post("/api/auth/verify"), "{\"token\":\"" + token + "\"}").with(csrf()))
                .andExpect(status().isGone()).andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));

        MockHttpSession s = login("new_user", "password-123");
        mvc.perform(get("/api/auth/me").session(s)).andExpect(jsonPath("$.user.username").value("new_user"));
    }

    @Test
    void signUpRules() throws Exception {
        Account taken = member("taken");
        String[] bad = {
                signUpBody("ab", "a@example.com"),                                // 아이디 짧음
                signUpBody("Upper_Case", "b@example.com"),                        // 대문자
                signUpBody("good_name", "not-an-email"),                          // 이메일
                signUpBody("good_name", "c@example.com").replace("\"ageConfirmed\":true", "\"ageConfirmed\":false"),
                signUpBody("good_name", "d@example.com").replace("\"termsAgreed\":true", "\"termsAgreed\":false"),
                signUpBody("good_name", "e@example.com").replace("2026-12-09-draft", "old"),
                signUpBody("good_name", "f@example.com").replace("password-123", "short"),
        };
        int i = 0;
        for (String b : bad) {
            mvc.perform(json(post("/api/auth/signup"), b).with(csrf()).with(ip("10.2.0." + i++))).andExpect(status().isBadRequest());
        }
        mvc.perform(json(post("/api/auth/signup"), signUpBody(taken.getUsername(), "g@example.com")).with(csrf()).with(ip("10.2.1.1")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
        mvc.perform(json(post("/api/auth/signup"), signUpBody("other_name", taken.getEmail().toUpperCase())).with(csrf()).with(ip("10.2.1.2")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void signUpReplacesPendingAccount() throws Exception {
        // 공격자가 남의 이메일로 먼저 가입해 둔다 (인증 안 됨)
        mvc.perform(json(post("/api/auth/signup"), signUpBody("squatter", "victim@example.com")).with(csrf()).with(ip("10.6.0.1")))
                .andExpect(status().isCreated());
        String oldToken = tokenFromMail("victim@example.com");
        // 진짜 주인이 같은 이메일로 가입하면 409가 아니라 새 계정이 된다
        mvc.perform(json(post("/api/auth/signup"), signUpBody("owner_1", "victim@example.com")).with(csrf()).with(ip("10.6.0.2")))
                .andExpect(status().isCreated());
        assertThat(accounts.findByUsername("squatter")).isEmpty();
        assertThat(accounts.findByEmail("victim@example.com").orElseThrow().getUsername()).isEqualTo("owner_1");
        // 앞 계정의 인증 링크는 더는 없다
        mvc.perform(json(post("/api/auth/verify"), "{\"token\":\"" + oldToken + "\"}").with(csrf())).andExpect(status().isBadRequest());
        // 인증 안 된 계정의 아이디도 다시 쓸 수 있다
        mvc.perform(json(post("/api/auth/signup"), signUpBody("owner_1", "other@example.com")).with(csrf()).with(ip("10.6.0.3")))
                .andExpect(status().isCreated());
        assertThat(accounts.findByEmail("victim@example.com")).isEmpty();
    }

    @Test
    void expiredTokenIsRefused() throws Exception {
        Account a = member("expired");
        String raw = Tokens.newToken();
        tokens.save(new AccountToken(a, AccountToken.Kind.RESET, Tokens.hash(raw), LocalDateTime.now().minusMinutes(1)));
        mvc.perform(json(post("/api/auth/reset"), "{\"token\":\"" + raw + "\",\"password\":\"new-password-1\"}").with(csrf()))
                .andExpect(status().isGone());
        // 다른 종류(인증용) 자리에 재설정 토큰을 넣어도 안 된다
        mvc.perform(json(post("/api/auth/verify"), "{\"token\":\"" + raw + "\"}").with(csrf())).andExpect(status().isBadRequest());
    }

    @Test
    void resetEndsAllSessionsAndTokenWorksOnce() throws Exception {
        Account a = member("resetter");
        MockHttpSession phone = login(a);
        MockHttpSession laptop = login(a);
        mvc.perform(get("/api/auth/me").session(phone)).andExpect(jsonPath("$.user.username").value(a.getUsername()));

        mvc.perform(json(post("/api/auth/forgot"), "{\"email\":\"" + a.getEmail() + "\"}").with(csrf())).andExpect(status().isAccepted());
        String token = tokenFromMail(a.getEmail());
        assertThat(mailer.recent().get(0).text()).contains("아이디: " + a.getUsername());
        // 새로 요청하면 앞의 링크는 못 쓴다
        mvc.perform(json(post("/api/auth/forgot"), "{\"email\":\"" + a.getEmail() + "\"}").with(csrf())).andExpect(status().isAccepted());
        String token2 = tokenFromMail(a.getEmail());
        mvc.perform(json(post("/api/auth/reset"), "{\"token\":\"" + token + "\",\"password\":\"new-password-1\"}").with(csrf()))
                .andExpect(status().isGone());

        mvc.perform(json(post("/api/auth/reset"), "{\"token\":\"" + token2 + "\",\"password\":\"new-password-1\"}").with(csrf()))
                .andExpect(status().isNoContent());
        // 재설정 전 세션은 모두 끊긴다
        mvc.perform(get("/api/auth/me").session(phone)).andExpect(jsonPath("$.user").value(nullValue()));
        mvc.perform(json(post("/api/maps"), "{\"workId\":1}").session(laptop).with(csrf())).andExpect(status().isUnauthorized());
        // 같은 토큰을 다시 쓸 수 없다
        mvc.perform(json(post("/api/auth/reset"), "{\"token\":\"" + token2 + "\",\"password\":\"other-password-2\"}").with(csrf()))
                .andExpect(status().isGone());
        // 예전 비밀번호는 안 되고 새 비밀번호는 된다
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"" + a.getUsername() + "\",\"password\":\"password-123\"}").with(csrf()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("BAD_LOGIN"));
        login(a.getUsername(), "new-password-1");
    }

    @Test
    void forgotOnPendingAccountSetsPasswordAndVerifies() throws Exception {
        // 공격자가 남의 이메일과 자기 비밀번호로 가입해 둔다
        mvc.perform(json(post("/api/auth/signup"), signUpBody("pending_1", "pending@example.com")).with(csrf()).with(ip("10.7.0.1")))
                .andExpect(status().isCreated());
        String verifyToken = tokenFromMail("pending@example.com");
        // 주인이 비밀번호 찾기를 하면 인증 메일이 아니라 재설정 링크가 온다
        mvc.perform(json(post("/api/auth/forgot"), "{\"email\":\"pending@example.com\"}").with(csrf())).andExpect(status().isAccepted());
        assertThat(mailer.recent().get(0).text()).contains("/reset?token=");
        String token = tokenFromMail("pending@example.com");
        assertThat(token).isNotEqualTo(verifyToken);
        mvc.perform(json(post("/api/auth/reset"), "{\"token\":\"" + token + "\",\"password\":\"owner-password-1\"}").with(csrf()))
                .andExpect(status().isNoContent());
        // 이메일 인증도 끝나고, 공격자 비밀번호는 안 된다
        assertThat(accounts.findByUsername("pending_1").orElseThrow().isVerified()).isTrue();
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"pending_1\",\"password\":\"password-123\"}").with(csrf()))
                .andExpect(status().isUnauthorized());
        login("pending_1", "owner-password-1");
    }

    @Test
    void forgotDoesNotRevealAccounts() throws Exception {
        int before = mailer.recent().size();
        mvc.perform(json(post("/api/auth/forgot"), "{\"email\":\"nobody@example.com\"}").with(csrf())).andExpect(status().isAccepted());
        assertThat(mailer.recent().size()).isEqualTo(before);
    }

    @Test
    void csrfTokenIsRequiredForChanges() throws Exception {
        Account a = member("csrf");
        MockHttpSession s = login(a);
        mvc.perform(json(post("/api/works"), "{\"title\":\"CSRF 없음\"}").session(s)).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/works"), "{\"title\":\"CSRF 있음\"}").session(s).with(csrf())).andExpect(status().isCreated());
        mvc.perform(json(post("/api/works"), "{\"title\":\"가짜 토큰\"}").session(s).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"x\",\"password\":\"y\"}")).andExpect(status().isForbidden());
    }

    @Test
    void basicAuthHeaderIsIgnored() throws Exception {
        Account a = member("basic");
        String basic = java.util.Base64.getEncoder().encodeToString((a.getUsername() + ":password-123").getBytes());
        mvc.perform(json(post("/api/works"), "{\"title\":\"basic\"}").header("Authorization", "Basic " + basic).with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginIsRateLimitedPerUsernameAndIp() throws Exception {
        Account a = member("limited");
        for (int i = 0; i < 5; i++) {
            mvc.perform(json(post("/api/auth/login"), "{\"username\":\"" + a.getUsername() + "\",\"password\":\"wrong-pass\"}")
                    .with(csrf()).with(ip("10.3.0." + i))).andExpect(status().isUnauthorized());
        }
        // 아이디마다 5분에 5번: 맞는 비밀번호라도 6번째는 막힌다
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"" + a.getUsername() + "\",\"password\":\"password-123\"}")
                        .with(csrf()).with(ip("10.3.0.9")))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("TOO_MANY"));
        // IP마다 가입 1시간에 5번
        for (int i = 0; i < 5; i++) {
            mvc.perform(json(post("/api/auth/signup"), signUpBody("ab", "x@example.com")).with(csrf()).with(ip("10.4.0.1")))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(json(post("/api/auth/signup"), signUpBody("ok_name_9", "ok9@example.com")).with(csrf()).with(ip("10.4.0.1")))
                .andExpect(status().isTooManyRequests());
        // 재설정 메일: 같은 주소로 1시간에 3번
        for (int i = 0; i < 3; i++) {
            mvc.perform(json(post("/api/auth/forgot"), "{\"email\":\"" + a.getEmail() + "\"}").with(csrf()).with(ip("10.5.0." + i)))
                    .andExpect(status().isAccepted());
        }
        mvc.perform(json(post("/api/auth/forgot"), "{\"email\":\"" + a.getEmail() + "\"}").with(csrf()).with(ip("10.5.0.9")))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void logoutEndsSession() throws Exception {
        Account a = member("bye");
        MockHttpSession s = login(a);
        mvc.perform(post("/api/auth/logout").session(s).with(csrf())).andExpect(status().isNoContent());
        assertThat(s.isInvalid()).isTrue();
    }
}
