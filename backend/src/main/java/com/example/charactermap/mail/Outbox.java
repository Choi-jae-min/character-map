package com.example.charactermap.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 메일을 맡기는 곳. 바로 보내지 않고 Courier가 DB 일이 커밋된 뒤에 보낸다 (롤백되면 보내지 않음).
 * 메일이 실패해도 가입·초대 같은 요청은 그대로 남긴다 (사용자는 다시 보낼 수 있다).
 * link("/reset?token=…")는 사이트 주소(app.base-url)를 붙인다.
 */
@Component
public class Outbox {
    private final ApplicationEventPublisher events;
    private final String baseUrl;

    public Outbox(ApplicationEventPublisher events, @Value("${app.base-url}") String baseUrl) {
        this.events = events;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public void send(String to, String subject, String text) {
        events.publishEvent(new Mail(to, "[등장인물 관계도] " + subject, text));
    }

    public String link(String path) {
        return baseUrl + path;
    }
}
