package com.example.charactermap.mail;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;

/** 메일 보내기가 실패해도 예외를 밖으로 내지 않는다 (요청은 그대로, 로그에 warn). */
class CourierTest {
    @Test
    void failureDoesNotThrow() {
        Mailer broken = mail -> { throw new IllegalStateException("SMTP 시간 초과"); };
        Courier courier = new Courier(broken, false);
        assertThatCode(() -> courier.on(new Mail("a@example.com", "제목", "본문"))).doesNotThrowAnyException();
    }
}
