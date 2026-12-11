package com.example.charactermap.service;

import com.example.charactermap.common.ApiError;
import com.example.charactermap.common.BadRequestException;
import com.example.charactermap.domain.Account;
import com.example.charactermap.domain.AccountToken;
import com.example.charactermap.domain.AccountToken.Kind;
import com.example.charactermap.domain.RelMap;
import com.example.charactermap.domain.Work;
import com.example.charactermap.mail.Outbox;
import com.example.charactermap.repository.AccountRepository;
import com.example.charactermap.repository.MapRepository;
import com.example.charactermap.repository.MemberRepository;
import com.example.charactermap.repository.TokenRepository;
import com.example.charactermap.repository.WorkRepository;
import com.example.charactermap.security.AccountEnded;
import com.example.charactermap.security.Login;
import com.example.charactermap.security.RateLimiter;
import com.example.charactermap.security.RateLimiter.Rule;
import com.example.charactermap.security.Tokens;
import com.example.charactermap.share.AccessChanged;
import com.example.charactermap.web.dto.AccountDtos.AccountInfo;
import com.example.charactermap.web.dto.AccountDtos.SharedMap;
import com.example.charactermap.web.dto.AccountDtos.SignUp;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 가입, 이메일 인증, 로그인 확인, 비밀번호 찾기·재설정, 탈퇴 (정책 13~15장). */
@Service
@Transactional
public class AccountService {
    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9_]{4,20}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]{1,64}@[^@\\s]+\\.[^@\\s]+");
    static final Duration VERIFY_TTL = Duration.ofHours(24);
    static final Duration RESET_TTL = Duration.ofMinutes(30);

    private final AccountRepository accounts;
    private final TokenRepository tokens;
    private final MapRepository maps;
    private final MemberRepository members;
    private final WorkRepository works;
    private final PasswordEncoder encoder;
    private final Outbox outbox;
    private final RateLimiter limiter;
    private final ApplicationEventPublisher events;
    private final String termsVersion;
    /** 없는 아이디로 로그인할 때도 같은 시간이 걸리게 비교할 해시 */
    private final String dummyHash;

    public AccountService(AccountRepository accounts, TokenRepository tokens, MapRepository maps, MemberRepository members,
                          WorkRepository works,
                          PasswordEncoder encoder, Outbox outbox, RateLimiter limiter, ApplicationEventPublisher events,
                          @Value("${app.terms-version}") String termsVersion) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.maps = maps;
        this.members = members;
        this.works = works;
        this.encoder = encoder;
        this.outbox = outbox;
        this.limiter = limiter;
        this.events = events;
        this.termsVersion = termsVersion;
        this.dummyHash = encoder.encode("dummy-password-for-timing");
    }

    public String termsVersion() { return termsVersion; }

    // ---- 가입과 인증 ----

    public Account signUp(SignUp s, String ip) {
        limiter.check(Rule.SIGNUP_IP, ip);
        String username = s.username() == null ? "" : s.username().strip();
        String email = normalize(s.email());
        if (!USERNAME.matcher(username).matches()) throw new BadRequestException("아이디는 영문 소문자·숫자·밑줄(_) 4~20자예요.");
        checkPassword(s.password(), username);
        if (!EMAIL.matcher(email).matches() || email.length() > 254) throw new BadRequestException("이메일 주소를 확인해 주세요.");
        if (!Boolean.TRUE.equals(s.ageConfirmed())) throw new BadRequestException("만 14세 이상만 가입할 수 있어요.");
        if (!Boolean.TRUE.equals(s.termsAgreed())) throw new BadRequestException("이용약관과 개인정보처리방침에 동의해 주세요.");
        if (!termsVersion.equals(s.termsVersion())) throw new BadRequestException("약관이 바뀌었어요. 화면을 새로고침해 주세요.");
        // 인증 안 된 계정은 자리를 막지 않는다: 남의 이메일로 미리 가입해 두는 것을 막으려고 지우고 새로 만든다
        Account byName = accounts.findByUsername(username).orElse(null);
        Account byEmail = accounts.findByEmail(email).orElse(null);
        if (byName != null && byName.isVerified()) throw ApiError.usernameTaken();
        if (byEmail != null && byEmail.isVerified()) throw ApiError.emailTaken();
        if (byName != null) dropPending(byName);
        if (byEmail != null && byEmail != byName) dropPending(byEmail);
        accounts.flush(); // 지운 것을 먼저 DB에 보내야 아래 저장이 지운 행과 부딪히지 않는다
        // 동시 가입이 위 확인을 함께 지나쳐도 여기서 바로 유일 제약에 걸려 409로 바뀐다 (ApiExceptionHandler)
        Account a = accounts.saveAndFlush(Account.signUp(username, email, encoder.encode(s.password()), termsVersion));
        sendVerify(a);
        return a;
    }

    public void verify(String token) {
        AccountToken t = usable(token, Kind.VERIFY);
        t.use();
        t.getAccount().verifyEmail();
    }

    /** 인증 메일 다시 보내기. 가입 여부를 알려 주지 않으려고 늘 같은 응답. */
    public void resend(String rawEmail, String ip) {
        limiter.check(Rule.MAIL_IP, ip);
        String email = normalize(rawEmail);
        limiter.check(Rule.MAIL_TO, email);
        accounts.findByEmail(email).filter(a -> !a.isVerified()).ifPresent(this::sendVerify);
    }

    // ---- 로그인 ----

    /** 아이디·비밀번호 확인. 틀리면 어느 쪽이 틀렸는지 알려 주지 않는다. */
    @Transactional(readOnly = true)
    public Login login(String rawUsername, String password, String ip) {
        return login(rawUsername, password, ip, false);
    }

    /**
     * 로그인. 운영자 계정은 운영자 입구(adminEntry=true)로만, 일반 회원은 일반 입구로만 들어온다 (2026-12-10 결정).
     * 입구가 맞지 않아도 비밀번호가 틀린 것과 같은 안내를 보내서, 어느 아이디가 운영자인지 알려 주지 않는다.
     */
    public Login login(String rawUsername, String password, String ip, boolean adminEntry) {
        limiter.check(Rule.LOGIN_IP, ip);
        String username = rawUsername == null ? "" : rawUsername.strip();
        limiter.check(Rule.LOGIN_NAME, username);
        Account a = accounts.findByUsername(username).orElse(null);
        String hash = a == null || a.getPasswordHash() == null ? dummyHash : a.getPasswordHash();
        boolean ok = password != null && encoder.matches(password, hash);
        if (a == null || a.getPasswordHash() == null || !ok || a.isAdmin() != adminEntry) {
            throw new ApiError(HttpStatus.UNAUTHORIZED, "BAD_LOGIN", "아이디 또는 비밀번호가 맞지 않아요.");
        }
        if (!a.isVerified()) {
            throw new ApiError(HttpStatus.FORBIDDEN, "EMAIL_UNVERIFIED", "이메일 인증을 먼저 해 주세요. 인증 메일을 다시 보낼 수 있어요.");
        }
        return Login.of(a);
    }

    // ---- 비밀번호 찾기 ----

    /** 재설정 링크(아이디 포함)를 보낸다. 가입 여부와 상관없이 늘 같은 응답. */
    public void forgot(String rawEmail, String ip) {
        limiter.check(Rule.MAIL_IP, ip);
        String email = normalize(rawEmail);
        limiter.check(Rule.MAIL_TO, email);
        Account a = accounts.findByEmail(email).orElse(null);
        if (a == null) return;
        // 인증 안 된 계정에도 재설정 링크를 보낸다: 메일을 받은 사람이 비밀번호를 정해야 선점한 비밀번호가 남지 않는다
        String token = issue(a, Kind.RESET, RESET_TTL);
        outbox.send(a.getEmail(), "비밀번호 재설정",
                "아이디: " + a.getUsername() + "\n\n아래 링크에서 30분 안에 새 비밀번호를 정해 주세요. 링크는 한 번만 쓸 수 있어요.\n"
                        + outbox.link("/reset?token=" + token)
                        + "\n\n요청하지 않았다면 이 메일을 무시해 주세요.");
    }

    /** 새 비밀번호. 이 계정의 모든 세션이 끊긴다 (authVersion이 오름). 메일 링크로 왔으니 이메일 인증도 끝난다. */
    public void reset(String token, String password) {
        AccountToken t = usable(token, Kind.RESET);
        Account a = t.getAccount();
        checkPassword(password, a.getUsername());
        t.use();
        a.changePassword(encoder.encode(password));
        a.verifyEmail();
        events.publishEvent(new AccountEnded(a.getId()));
    }

    // ---- 탈퇴 ----

    @Transactional(readOnly = true)
    public AccountInfo info(Login login) {
        Account a = accounts.findById(login.id()).orElseThrow(ApiError::loginRequired);
        List<RelMap> owned = maps.findByOwnerIdOrderByUpdatedAtDesc(a.getId());
        List<SharedMap> shared = owned.stream()
                .map(m -> new SharedMap(m.getId(), m.getWork().getTitle(),
                        members.findByMapIdOrderByJoinedAtAsc(m.getId()).stream().map(x -> x.getAccount().getUsername()).toList()))
                .filter(s -> !s.members().isEmpty())
                .toList();
        return new AccountInfo(a.getUsername(), a.getEmail(), a.isAdmin(), owned.size(), shared);
    }

    /**
     * 비밀번호를 다시 확인하고 바로 지운다 (정책 14장): 계정, 작성한 관계도(시점·카드·사진·소속), 참여, 토큰.
     * 다른 관계도에 남긴 내용은 그대로 둔다.
     */
    public void withdraw(Login login, String password) {
        Account a = accounts.findById(login.id()).orElseThrow(ApiError::loginRequired);
        if (password == null || !encoder.matches(password, a.getPasswordHash())) {
            throw new ApiError(HttpStatus.FORBIDDEN, "BAD_PASSWORD", "비밀번호가 맞지 않아요.");
        }
        if (a.isAdmin()) throw ApiError.forbidden("운영자 계정은 탈퇴할 수 없어요.");
        List<RelMap> owned = maps.findByOwnerIdOrderByUpdatedAtDesc(a.getId());
        maps.deleteAll(owned);
        maps.flush();
        // 내가 만든 작품도 지운다 (그 작품의 관계도는 모두 내 것이라 위에서 지워졌다)
        for (Work w : works.findByOwnerId(a.getId())) {
            if (maps.findByWorkIdOrderByUpdatedAtDesc(w.getId()).isEmpty()) works.delete(w);
        }
        members.deleteByAccountId(a.getId());
        tokens.deleteByAccount(a);
        accounts.delete(a);
        owned.forEach(m -> events.publishEvent(AccessChanged.gone(m.getId())));
        events.publishEvent(new AccountEnded(a.getId()));
        log.info("탈퇴: 계정 {} 관계도 {}개 지움", a.getId(), owned.size());
    }

    // ---- 도우미 ----

    /** 인증 안 된 계정과 그 토큰을 지운다. 인증 전에는 로그인할 수 없어서 다른 데이터가 없다. */
    private void dropPending(Account a) {
        tokens.deleteByAccount(a);
        accounts.delete(a);
        log.info("가입: 인증 안 된 계정 {} 바꿈", a.getId());
    }

    private void sendVerify(Account a) {
        String token = issue(a, Kind.VERIFY, VERIFY_TTL);
        outbox.send(a.getEmail(), "이메일 인증",
                a.getUsername() + "님, 가입해 주셔서 고마워요.\n\n아래 링크를 24시간 안에 눌러 이메일 인증을 끝내 주세요.\n"
                        + outbox.link("/verify?token=" + token)
                        + "\n\n가입하지 않았다면 이 메일을 무시해 주세요.");
    }

    /** 앞서 보낸 같은 종류 토큰은 못 쓰게 하고 새 토큰을 만든다. 원문은 메일로만 나간다. */
    private String issue(Account a, Kind kind, Duration ttl) {
        LocalDateTime now = LocalDateTime.now();
        tokens.retire(a, kind, now);
        String token = Tokens.newToken();
        tokens.save(new AccountToken(a, kind, Tokens.hash(token), now.plus(ttl)));
        return token;
    }

    private AccountToken usable(String token, Kind kind) {
        if (token == null || token.isBlank()) throw new BadRequestException("링크가 올바르지 않아요.");
        AccountToken t = tokens.findByTokenHashAndKind(Tokens.hash(token.strip()), kind)
                .orElseThrow(() -> new BadRequestException("링크가 올바르지 않아요."));
        if (!t.usable(LocalDateTime.now())) {
            throw new ApiError(HttpStatus.GONE, "TOKEN_EXPIRED", "링크가 만료됐거나 이미 썼어요. 다시 요청해 주세요.");
        }
        return t;
    }

    private static void checkPassword(String password, String username) {
        if (password == null || password.length() < 8 || password.length() > 64) {
            throw new BadRequestException("비밀번호는 8~64자예요.");
        }
        if (password.equalsIgnoreCase(username)) throw new BadRequestException("비밀번호를 아이디와 다르게 정해 주세요.");
    }

    static String normalize(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
}
