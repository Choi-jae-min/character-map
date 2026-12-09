package com.example.charactermap.web;

import com.example.charactermap.security.CurrentUser;
import com.example.charactermap.security.Login;
import com.example.charactermap.security.SessionEnds;
import com.example.charactermap.service.AccountService;
import com.example.charactermap.web.dto.AccountDtos.AccountInfo;
import com.example.charactermap.web.dto.AccountDtos.Password;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/** 내 계정: 정보와 탈퇴 (정책 14장). */
@RestController
@RequestMapping("/api/account")
public class AccountController {
    private final AccountService accounts;
    private final SessionEnds ends;

    public AccountController(AccountService accounts, SessionEnds ends) {
        this.accounts = accounts;
        this.ends = ends;
    }

    @GetMapping
    public AccountInfo info() {
        return accounts.info(CurrentUser.require());
    }

    /** 비밀번호를 다시 확인하고 바로 지운다. 이 세션도 끝낸다. 다른 세션은 SessionCheck가 끊는다. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@RequestBody Password body, HttpServletRequest req) {
        Login login = CurrentUser.require();
        accounts.withdraw(login, body.password());
        HttpSession s = req.getSession(false);
        if (s != null) {
            ends.ended(s, login);
            s.invalidate();
        }
        SecurityContextHolder.clearContext();
    }
}
