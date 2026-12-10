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
 * 운영자 계정 하나를 **처음 한 번만** 만든다 (정책 13장, 2026-12-10 결정).
 * - 값은 환경 변수 ADMIN_USERNAME·ADMIN_PASSWORD·ADMIN_EMAIL에서만 온다. dev·운영은 deploy.sh가 Parameter Store
 *   (/charactermap/{env}/ADMIN_*, 비밀번호는 SecureString)에서 읽어 넣는다. 저장소·로그·메일에 비밀번호를 쓰지 않는다.
 * - ADMIN_PASSWORD가 없으면 아무것도 하지 않는다.
 * - 운영자 계정(role=ADMIN)이 없으면 하나 만든다. 운영자 계정이 있지만 아직 비밀번호가 없으면(V2가 만든 id 1)
 *   처음 준비로 보고 아이디·이메일·비밀번호를 채운다.
 * - **이미 비밀번호가 있는 운영자 계정은 건드리지 않는다.** 서버를 다시 켜거나 백업에서 되살려도 저장된 해시를 그대로 둔다.
 *   그래서 "비밀번호 찾기"나 계정 화면에서 바꾼 비밀번호가 재시작 뒤에도 남는다.
 * - 비밀번호를 환경 변수 값으로 다시 맞추는 건 따로 하는 명시적 작업뿐이다: 서버를 --rotate-admin-password 인자로
 *   한 번 실행한다 ({@link #rotatePassword()}, deploy/README.md "운영자 비밀번호 바꾸기"). 그 실행은 바꾸고 바로 끝난다.
 * - 다른 회원이 이미 쓰는 아이디·이메일로는 만들거나 채우지 않는다 (그 회원 계정을 가로채지 않게). 경고만 남긴다.
 * - 운영자 권한은 여기서만 생긴다. 가입·계정 API에는 역할을 정하는 칸이 없다.
 */
@Component
@Order(0)
public class AdminSetup implements ApplicationRunner {
    /** 이 인자로 켜면 비밀번호만 환경 변수 값으로 바꾸고 끝난다. */
    public static final String ROTATE = "rotate-admin-password";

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
        if (args != null && args.containsOption(ROTATE)) return; // 바꾸기 실행에서는 AdminRotation이 한다
        createIfMissing();
    }

    private boolean passwordOk() {
        if (password.isBlank()) {
            log.info("ADMIN_PASSWORD가 없어 운영자 계정을 만들지 않아요.");
            return false;
        }
        if (password.length() < 8 || password.length() > 64) {
            log.warn("ADMIN_PASSWORD 길이가 8~64자가 아니어서 운영자 계정을 만들거나 바꾸지 않아요.");
            return false;
        }
        return true;
    }

    /** 운영자 계정이 없거나 비밀번호가 아직 없을 때만 채운다. @return 새로 준비했으면 true */
    @Transactional
    public boolean createIfMissing() {
        if (!passwordOk()) return false;
        Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElse(null);
        if (admin != null && admin.getPasswordHash() != null) {
            log.info("운영자 계정이 이미 있어요 ({}). 저장된 비밀번호를 그대로 둬요.", admin.getUsername());
            return false;
        }
        if (!username.isBlank() && !USERNAME.matcher(username).matches()) {
            log.warn("ADMIN_USERNAME은 영문 소문자·숫자·밑줄 4~20자예요.");
        }
        if (admin == null) {
            String name = USERNAME.matcher(username).matches() ? username : "admin";
            if (accounts.existsByUsername(name)) {
                log.warn("운영자 계정이 없는데 아이디 {}를 다른 회원이 쓰고 있어 만들지 않아요.", name);
                return false;
            }
            admin = accounts.save(new Account(name, Account.Role.ADMIN));
        } else if (USERNAME.matcher(username).matches() && !username.equals(admin.getUsername())) {
            if (accounts.findByUsername(username).isEmpty()) admin.setUsername(username);
            else log.warn("ADMIN_USERNAME을 다른 회원이 쓰고 있어 운영자 아이디를 바꾸지 않아요.");
        }
        if (!email.isBlank() && !email.equals(admin.getEmail())) {
            if (accounts.findByEmail(email).isEmpty()) admin.setEmail(email);
            else log.warn("ADMIN_EMAIL을 다른 계정이 쓰고 있어 운영자 이메일을 넣지 않아요.");
        }
        admin.changePassword(encoder.encode(password));
        admin.verifyEmail();
        log.info("운영자 계정을 처음 준비했어요: {}", admin.getUsername());
        return true;
    }

    /**
     * 명시적 비밀번호 바꾸기: 운영자 계정의 비밀번호만 ADMIN_PASSWORD 값으로 바꾼다. 아이디·이메일은 그대로.
     * 서버가 켜질 때 저절로 불리지 않는다. --rotate-admin-password 인자로 켠 한 번의 실행에서만 부른다.
     * @return 바꿨으면 true
     */
    @Transactional
    public boolean rotatePassword() {
        if (!passwordOk()) return false;
        Account admin = accounts.findFirstByRoleOrderByIdAsc(Account.Role.ADMIN).orElse(null);
        if (admin == null) {
            log.warn("운영자 계정이 없어 비밀번호를 바꾸지 않아요. 먼저 보통으로 켜서 만들어요.");
            return false;
        }
        admin.changePassword(encoder.encode(password));
        log.info("운영자 비밀번호를 바꿨어요: {}", admin.getUsername());
        return true;
    }
}
