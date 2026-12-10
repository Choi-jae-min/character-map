package com.example.charactermap.account;

import com.example.charactermap.domain.Account;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 운영자 전용 입구 (2026-12-10 결정).
 * - 운영자 계정은 /api/auth/admin/login으로만, 회원은 /api/auth/login으로만 들어온다. 어긋나면 비밀번호가 틀린 것과 같은 401.
 * - 가입·계정 요청에 role·admin 칸을 넣어도 운영자 권한을 얻을 수 없다.
 */
class AdminLoginTest extends ApiTest {
    private static final String ADMIN = "{\"username\":\"boss\",\"password\":\"admin-pass-1234\"}";

    @Test
    void adminEntersOnlyThroughAdminLogin() throws Exception {
        mvc.perform(json(post("/api/auth/admin/login"), ADMIN).with(csrf()).with(ip("10.1.0.1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.admin").value(true));
        mvc.perform(json(post("/api/auth/login"), ADMIN).with(csrf()).with(ip("10.1.0.2")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("BAD_LOGIN"))
                .andExpect(jsonPath("$.detail").value("아이디 또는 비밀번호가 맞지 않아요."));
    }

    @Test
    void memberCannotUseAdminLogin() throws Exception {
        Account a = member("plain");
        String body = "{\"username\":\"" + a.getUsername() + "\",\"password\":\"password-123\"}";
        mvc.perform(json(post("/api/auth/admin/login"), body).with(csrf()).with(ip("10.1.0.3")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("BAD_LOGIN"))
                .andExpect(jsonPath("$.detail").value("아이디 또는 비밀번호가 맞지 않아요."));
        // 틀린 비밀번호로도 같은 안내 (운영자 아이디인지 알려 주지 않음)
        mvc.perform(json(post("/api/auth/admin/login"), "{\"username\":\"boss\",\"password\":\"wrong-pass-1\"}").with(csrf()).with(ip("10.1.0.4")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("BAD_LOGIN"));
        mvc.perform(json(post("/api/auth/login"), body).with(csrf()).with(ip("10.1.0.5"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value(false));
    }

    @Test
    void signupCannotGrantAdmin() throws Exception {
        String name = "sneaky_" + System.nanoTime() % 100000;
        mvc.perform(json(post("/api/auth/signup"), "{\"username\":\"" + name + "\",\"password\":\"password-123\",\"email\":\"" + name
                        + "@example.com\",\"ageConfirmed\":true,\"termsAgreed\":true,\"termsVersion\":\"2026-12-09-draft\","
                        + "\"role\":\"ADMIN\",\"admin\":true,\"authorities\":[\"ROLE_ADMIN\"]}").with(csrf()).with(ip("10.1.0.6")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.admin").value(false));
        Account a = accounts.findByUsername(name).orElseThrow();
        assertThat(a.getRole()).isEqualTo(Account.Role.USER);
        a.verifyEmail();
        accounts.save(a);

        MockHttpSession s = login(name, "password-123");
        mvc.perform(get("/api/auth/me").session(s)).andExpect(jsonPath("$.user.admin").value(false));
        mvc.perform(get("/api/admin/removals").session(s)).andExpect(status().isForbidden());
        // 계정 API에는 역할을 바꾸는 길이 없다
        for (var b : new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[]{
                patch("/api/account"), put("/api/account"), post("/api/account")}) {
            mvc.perform(json(b, "{\"role\":\"ADMIN\",\"admin\":true}").session(s).with(csrf())).andExpect(status().isMethodNotAllowed());
        }
        assertThat(accounts.findByUsername(name).orElseThrow().getRole()).isEqualTo(Account.Role.USER);
        mvc.perform(json(post("/api/auth/admin/login"), "{\"username\":\"" + name + "\",\"password\":\"password-123\"}")
                .with(csrf()).with(ip("10.1.0.7"))).andExpect(status().isUnauthorized());
    }
}
