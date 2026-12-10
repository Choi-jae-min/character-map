package com.example.charactermap.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 운영자 비밀번호 바꾸기 전용 실행 (deploy/README.md "운영자 비밀번호 바꾸기").
 * 서버를 --rotate-admin-password 인자로 켰을 때만 AdminSetup.rotatePassword()를 부르고 바로 끝난다.
 * 보통 켜기·재시작·배포에서는 아무것도 하지 않는다.
 */
@Component
@Order(1)
public class AdminRotation implements ApplicationRunner {
    private final AdminSetup setup;
    private final ConfigurableApplicationContext ctx;

    public AdminRotation(AdminSetup setup, ConfigurableApplicationContext ctx) {
        this.setup = setup;
        this.ctx = ctx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.containsOption(AdminSetup.ROTATE)) return;
        boolean done = setup.rotatePassword();
        System.exit(SpringApplication.exit(ctx, () -> done ? 0 : 1));
    }
}
