package com.example.charactermap.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 메일을 보내는 곳. 메일이 실패해도 가입·초대 같은 요청은 그대로 남긴다 (사용자는 다시 보낼 수 있다).
 * link("/reset?token=…")는 사이트 주소(app.base-url)를 붙인다.
 */
@Component
public class Outbox {
    private static final Logger log = LoggerFactory.getLogger(Outbox.class);

    private final Mailer mailer;
    private final String baseUrl;

    public Outbox(Mailer mailer, @Value("${app.base-url}") String baseUrl) {
        this.mailer = mailer;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public void send(String to, String subject, String text) {
        try {
            mailer.send(new Mail(to, "[등장인물 관계도] " + subject, text));
        } catch (RuntimeException e) {
            log.warn("메일을 보내지 못했어요: {}", e.getMessage());
        }
    }

    public String link(String path) {
        return baseUrl + path;
    }
}
