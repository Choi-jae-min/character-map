package com.example.charactermap.security;

import com.example.charactermap.domain.Account;
import com.example.charactermap.repository.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자 계정(V2에서 만든 id 1)에 환경 변수 ADMIN_USERNAME·ADMIN_PASSWORD·ADMIN_EMAIL을 채운다 (정책 13장).
 * 값이 없으면 운영자는 로그인할 수 없고, 예시 관계도의 주인으로만 남는다. 비밀번호는 로그에 쓰지 않는다.
 */
@Component
@Order(0)
public class AdminSetup implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminSetup.class);

    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;
    private final String email;

    public AdminSetup(AccountRepository accounts, PasswordEncoder encoder,
                      @Value("${app.admin.username:}") String username,
                      @Value("${app.admin.password:}") String password,
                      @Value("${app.admin.email:}") String email) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.username = username.strip();
        this.password = password;
        this.email = email.strip().toLowerCase();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password.isBlank()) {
            log.info("ADMIN_PASSWORD가 없어 운영자 로그인을 켜지 않아요.");
            return;
        }
        Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElseThrow();
        if (!username.isBlank()) admin.setUsername(username);
        if (!email.isBlank()) admin.setEmail(email);
        if (admin.getPasswordHash() == null || !encoder.matches(password, admin.getPasswordHash())) {
            admin.changePassword(encoder.encode(password));
        }
        admin.verifyEmail();
        log.info("운영자 계정 준비: {}", admin.getUsername());
    }
}
