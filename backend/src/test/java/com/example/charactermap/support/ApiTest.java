package com.example.charactermap.support;

import com.example.charactermap.domain.Account;
import com.example.charactermap.mail.LogMailer;
import com.example.charactermap.mail.Mail;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.security.RateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 기능 시험 바탕: 보안 필터를 켠 MockMvc, 회원 만들기·로그인, 메일함. */
@SpringBootTest
public abstract class ApiTest {
    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired protected WebApplicationContext ctx;
    @Autowired protected AccountRepository accounts;
    @Autowired protected MapRepository maps;
    @Autowired protected WorkRepository works;
    @Autowired protected PasswordEncoder encoder;
    @Autowired protected RateLimiter limiter;
    @Autowired protected LogMailer mailer;
    protected MockMvc mvc;

    @BeforeEach
    void setUpMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(ctx).apply(springSecurity()).build();
        limiter.reset();
    }

    /** 이메일 인증까지 마친 회원. 아이디는 시험마다 겹치지 않게. */
    protected Account member(String prefix) {
        String name = (prefix + "_" + SEQ.incrementAndGet()).toLowerCase();
        Account a = Account.signUp(name, name + "@example.com", encoder.encode("password-123"), "2026-12-09-draft");
        a.verifyEmail();
        return accounts.save(a);
    }

    protected MockHttpSession login(Account a) throws Exception {
        return login(a.getUsername(), "password-123");
    }

    /** 운영자(시험 설정의 boss)는 운영자 입구로만 들어온다. */
    protected MockHttpSession loginAdmin() throws Exception {
        return login("/api/auth/admin/login", "boss", "admin-pass-1234");
    }

    protected MockHttpSession login(String username, String password) throws Exception {
        return login("/api/auth/login", username, password);
    }

    private MockHttpSession login(String path, String username, String password) throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(json(post(path), "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}")
                        .session(session).with(csrf()).with(ip("10.9.9." + SEQ.incrementAndGet() % 250)))
                .andExpect(status().isOk());
        return session;
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
        return b.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static org.springframework.test.web.servlet.request.RequestPostProcessor ip(String addr) {
        return r -> {
            r.setRemoteAddr(addr);
            return r;
        };
    }

    /** 가장 최근 메일(to)에서 token= 뒤 글자를 꺼낸다. */
    protected String tokenFromMail(String to) {
        Mail m = mailer.recent().stream().filter(x -> x.to().equals(to)).findFirst().orElseThrow();
        Matcher mt = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(m.text());
        if (!mt.find()) throw new AssertionError("토큰이 없어요: " + m.text());
        return mt.group(1);
    }

    protected static String body(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }
}
