package com.example.charactermap.account;

import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.support.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 동시 가입: 중복 확인을 함께 지나쳐도 DB 유일 제약에서 500이 아니라 409 (USERNAME_TAKEN, EMAIL_TAKEN). */
class SignUpRaceTest extends ApiTest {
    @MockitoSpyBean AccountRepository repo;

    private String body(String name, String email) {
        return "{\"username\":\"" + name + "\",\"password\":\"password-123\",\"email\":\"" + email
                + "\",\"ageConfirmed\":true,\"termsAgreed\":true,\"termsVersion\":\"2026-12-09-draft\"}";
    }

    @Test
    void duplicateAtSaveIsConflict() throws Exception {
        Account taken = member("race");
        // 다른 요청이 확인과 저장 사이에 먼저 가입한 상황: 확인은 '없음'으로 지나간다
        doReturn(Optional.empty()).when(repo).findByUsername(anyString());
        doReturn(Optional.empty()).when(repo).findByEmail(anyString());

        mvc.perform(json(post("/api/auth/signup"), body(taken.getUsername(), "race_new@example.com")).with(csrf()).with(ip("10.3.0.1")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USERNAME_TAKEN"))
                .andExpect(jsonPath("$.detail").value("이미 쓰는 아이디예요."));
        mvc.perform(json(post("/api/auth/signup"), body("race_other", taken.getEmail())).with(csrf()).with(ip("10.3.0.2")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }
}
