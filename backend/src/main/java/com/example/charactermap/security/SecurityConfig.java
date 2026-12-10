package com.example.charactermap.security;

import com.example.charactermap.repository.AccountRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 로그인·권한 (정책 13장).
 * - 세션 쿠키 로그인. 쿠키 모양(HttpOnly, Secure, SameSite=Lax)은 application.properties에서 정한다.
 * - CSRF: XSRF-TOKEN 쿠키를 화면이 읽어 X-XSRF-TOKEN 머리글로 돌려보낸다.
 * - httpBasic·formLogin은 끈다. 로그인은 세션 쿠키로만 한다 (Authorization: Basic 머리글은 읽지 않는다).
 * - URL 규칙은 굵게만 정한다: 읽기(GET)는 열어 두고 관계도마다 AccessGuard가 다시 본다. 쓰기는 로그인, /api/admin은 운영자.
 */
@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        // {bcrypt} 접두어가 붙은 BCrypt. 나중에 방식을 바꿔도 예전 해시를 읽을 수 있다.
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    SecurityContextRepository contextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    SessionEnds sessionEnds() {
        return new SessionEnds();
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http, AccountRepository accounts, SecurityContextRepository contexts,
                            SessionEnds ends) throws Exception {
        http
                .csrf(c -> c.spa())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .securityContext(s -> s.securityContextRepository(contexts))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) ->
                                write(res, 401, "LOGIN_REQUIRED", "로그인이 필요해요."))
                        .accessDeniedHandler((req, res, ex) ->
                                write(res, 403, "FORBIDDEN", "이 요청을 할 수 없어요. 화면을 새로고침해 주세요.")))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/**").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .addFilterAfter(new SessionCheck(accounts, ends::ended), SecurityContextHolderFilter.class);
        return http.build();
    }

    // 고정 문구만 쓰므로 JSON을 직접 만든다
    private static void write(HttpServletResponse res, int status, String code, String detail) throws IOException {
        res.setStatus(status);
        res.setContentType("application/problem+json;charset=UTF-8");
        String body = "{\"status\":" + status + ",\"code\":\"" + code + "\",\"detail\":\"" + detail + "\"}";
        res.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
    }
}
