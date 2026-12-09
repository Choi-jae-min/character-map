package com.example.charactermap.security;

import com.example.charactermap.repository.AccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.function.BiConsumer;

/**
 * 세션의 로그인이 아직 유효한지 매 요청 확인한다.
 * 계정이 지워졌거나(탈퇴) 비밀번호를 바꿔 authVersion이 올랐으면 세션을 끊고 비회원으로 처리한다 (정책 14·15장).
 */
public class SessionCheck extends OncePerRequestFilter {
    private final AccountRepository accounts;
    private final BiConsumer<HttpSession, Login> onEnd;

    public SessionCheck(AccountRepository accounts, BiConsumer<HttpSession, Login> onEnd) {
        this.accounts = accounts;
        this.onEnd = onEnd;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Login login = CurrentUser.get().orElse(null);
        if (login != null) {
            boolean valid = accounts.findById(login.id())
                    .map(a -> a.getAuthVersion() == login.authVersion())
                    .orElse(false);
            if (!valid) {
                SecurityContextHolder.clearContext();
                HttpSession s = req.getSession(false);
                if (s != null) {
                    onEnd.accept(s, login);
                    s.invalidate();
                }
            }
        }
        chain.doFilter(req, res);
    }
}
