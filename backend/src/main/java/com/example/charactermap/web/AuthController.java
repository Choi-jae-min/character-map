package com.example.charactermap.web;

import com.example.charactermap.domain.Account;
import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import com.example.charactermap.security.SessionEnds;
import com.example.charactermap.service.AccountService;
import com.example.charactermap.web.dto.AccountDtos.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 가입·인증·로그인·로그아웃·비밀번호 찾기 (정책 13·15장). 모두 CSRF 토큰이 필요하다. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AccountService accounts;
    private final SecurityContextRepository contexts;
    private final SessionEnds ends;

    public AuthController(AccountService accounts, SecurityContextRepository contexts, SessionEnds ends) {
        this.accounts = accounts;
        this.contexts = contexts;
        this.ends = ends;
    }

    /** 지금 로그인한 사람(없으면 user=null)과 가입 때 보낼 약관 버전. CSRF 쿠키도 이때 받는다. */
    @GetMapping("/me")
    public Me me() {
        User user = CurrentUser.get().map(l -> new User(l.id(), l.username(), l.admin())).orElse(null);
        return new Me(user, accounts.termsVersion());
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public User signUp(@RequestBody SignUp body, HttpServletRequest req) {
        Account a = accounts.signUp(body, req.getRemoteAddr());
        return new User(a.getId(), a.getUsername(), false);
    }

    @PostMapping("/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@RequestBody Token body) {
        accounts.verify(body.token());
    }

    @PostMapping("/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resend(@RequestBody Email body, HttpServletRequest req) {
        accounts.resend(body.email(), req.getRemoteAddr());
    }

    /** 회원 로그인. 운영자 계정은 여기로 들어올 수 없다 (/admin/login). */
    @PostMapping("/login")
    public User login(@RequestBody LoginForm body, HttpServletRequest req, HttpServletResponse res) {
        return start(accounts.login(body.username(), body.password(), req.getRemoteAddr(), false), req, res);
    }

    /**
     * 운영자 전용 입구 (2026-12-10 결정). 서버가 계정의 역할(ADMIN)을 확인하고, 아니면 일반 로그인 실패와 같은 401.
     * 운영자 권한은 DB의 account.role에서만 오고, 가입·로그인 요청에 적은 값으로는 얻을 수 없다.
     */
    @PostMapping("/admin/login")
    public User adminLogin(@RequestBody LoginForm body, HttpServletRequest req, HttpServletResponse res) {
        return start(accounts.login(body.username(), body.password(), req.getRemoteAddr(), true), req, res);
    }

    /** 로그인하면 세션 번호를 새로 받는다 (세션 고정 공격 막기). */
    private User start(Login login, HttpServletRequest req, HttpServletResponse res) {
        if (req.getSession(false) != null) req.changeSessionId();
        else req.getSession(true);
        var authorities = List.of(new SimpleGrantedAuthority(login.admin() ? "ROLE_ADMIN" : "ROLE_USER"));
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(login, null, authorities));
        SecurityContextHolder.setContext(ctx);
        contexts.saveContext(ctx, req, res);
        return new User(login.id(), login.username(), login.admin());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest req) {
        HttpSession s = req.getSession(false);
        if (s != null) {
            CurrentUser.get().ifPresent(l -> ends.ended(s, l));
            s.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    @PostMapping("/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgot(@RequestBody Email body, HttpServletRequest req) {
        accounts.forgot(body.email(), req.getRemoteAddr());
    }

    /** 새 비밀번호. 이 계정의 모든 세션이 끊긴다. 지금 세션도 끊고 새 비밀번호로 다시 로그인하게 한다. */
    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@RequestBody Reset body, HttpServletRequest req) {
        accounts.reset(body.token(), body.password());
        HttpSession s = req.getSession(false);
        if (s != null) s.invalidate();
        SecurityContextHolder.clearContext();
    }
}
