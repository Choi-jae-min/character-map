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
 * 운영자 계정 하나를 준비한다 (정책 13장). 서버가 켜질 때마다 돌아도 결과가 같다 (여러 번 돌려도 운영자는 하나).
 * - 값은 환경 변수 ADMIN_USERNAME·ADMIN_PASSWORD·ADMIN_EMAIL에서만 온다. dev·운영은 deploy.sh가 Parameter Store
 *   (/charactermap/{env}/ADMIN_*, 비밀번호는 SecureString)에서 읽어 넣는다. 저장소·로그·메일에 비밀번호를 쓰지 않는다.
 * - ADMIN_PASSWORD가 없으면 아무것도 하지 않는다 (운영자는 로그인할 수 없음).
 * - 운영자 계정(role=ADMIN)이 있으면 가장 앞 번호 하나를 채운다 (V2가 id 1을 만든다). 없으면 하나 만든다.
 * - 다른 회원이 이미 쓰는 아이디·이메일로는 바꾸지 않는다 (그 회원 계정을 가로채지 않게). 경고만 남긴다.
 * - 운영자 권한은 여기서만 생긴다. 가입·계정 API에는 역할을 정하는 칸이 없다.
 */
@Component
@Order(0)
public class AdminSetup implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminSetup.class);
    private static final java.util.regex.Pattern USERNAME = java.util.regex.Pattern.compile("[a-z0-9_]{4,20}");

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
        if (password.length() < 8 || password.length() > 64) {
            log.warn("ADMIN_PASSWORD 길이가 8~64자가 아니어서 운영자 계정을 바꾸지 않아요.");
            return;
        }
        if (!username.isBlank() && !USERNAME.matcher(username).matches()) {
            log.warn("ADMIN_USERNAME은 영문 소문자·숫자·밑줄 4~20자예요. 아이디는 바꾸지 않아요.");
        }
        Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElse(null);
        if (admin == null) {
            String name = USERNAME.matcher(username).matches() ? username : "admin";
            if (accounts.existsByUsername(name)) {
                log.warn("운영자 계정이 없는데 아이디 {}를 다른 회원이 쓰고 있어 만들지 않아요.", name);
                return;
            }
            admin = accounts.save(new Account(name, Account.Role.ADMIN));
            log.info("운영자 계정을 새로 만들었어요: {}", name);
        }
        if (USERNAME.matcher(username).matches() && !username.equals(admin.getUsername())) {
            Account other = accounts.findByUsername(username).orElse(null);
            if (other == null) admin.setUsername(username);
            else log.warn("ADMIN_USERNAME을 다른 회원이 쓰고 있어 운영자 아이디를 바꾸지 않아요.");
        }
        if (!email.isBlank() && !email.equals(admin.getEmail())) {
            Account other = accounts.findByEmail(email).orElse(null);
            if (other == null) admin.setEmail(email);
            else log.warn("ADMIN_EMAIL을 다른 계정이 쓰고 있어 운영자 이메일을 바꾸지 않아요.");
        }
        if (admin.getPasswordHash() == null || !encoder.matches(password, admin.getPasswordHash())) {
            admin.changePassword(encoder.encode(password));
        }
        admin.verifyEmail();
        log.info("운영자 계정 준비: {}", admin.getUsername());
    }
}
