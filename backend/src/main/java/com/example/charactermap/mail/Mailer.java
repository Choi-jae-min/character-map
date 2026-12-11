package com.example.charactermap.mail;

/**
 * 메일 보내기 (정책 13장: 인증, 비밀번호 재설정, 초대, 16장: 신고로 내림 알림).
 * app.mail.provider=log(기본: 로그·파일에 남김) / ses(AWS SES v2) / smtp(Gmail 등).
 */
public interface Mailer {
    void send(Mail mail);
}
