package com.example.charactermap.service;

import com.example.charactermap.domain.Account.Role;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.TokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 하루 한 번 정리: 기한 안에 인증하지 않은 회원 계정, 다 쓰거나 만료된 토큰.
 * 운영자·인증한 계정은 지우지 않는다.
 */
@Component
@EnableScheduling
public class AccountCleanup {
    private static final Logger log = LoggerFactory.getLogger(AccountCleanup.class);

    private final AccountRepository accounts;
    private final TokenRepository tokens;
    private final Duration unverifiedAge;
    private final Duration tokenGrace;

    public AccountCleanup(AccountRepository accounts, TokenRepository tokens,
                          @Value("${app.cleanup.unverified-age:7d}") Duration unverifiedAge,
                          @Value("${app.cleanup.token-grace:1d}") Duration tokenGrace) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.unverifiedAge = unverifiedAge;
        this.tokenGrace = tokenGrace;
    }

    @Scheduled(cron = "${app.cleanup.cron:0 30 4 * * *}")
    @Transactional
    public void run() {
        LocalDateTime now = LocalDateTime.now();
        int removed = accounts.deleteUnverified(Role.USER, now.minus(unverifiedAge));
        int stale = tokens.deleteStale(now.minus(tokenGrace));
        log.info("정리: 인증 안 한 계정 {}개, 지난 토큰 {}개 지움", removed, stale);
    }
}
