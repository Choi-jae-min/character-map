package com.example.charactermap.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * SMTP로 보낸다 (도메인·SES 없이 Gmail 앱 비밀번호로).
 * 접속 설정은 spring.mail.*(MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD), 글자 메일 UTF-8.
 * Gmail은 로그인한 주소로만 보내므로 MAIL_FROM은 MAIL_USERNAME과 같은 주소여야 한다.
 */
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "smtp")
public class SmtpMailer implements Mailer {
    private final JavaMailSender sender;
    private final String from;

    public SmtpMailer(JavaMailSender sender, @Value("${app.mail.from}") String from) {
        if (from.isBlank()) throw new IllegalStateException("app.mail.from(MAIL_FROM)이 비어 있어요.");
        this.sender = sender;
        this.from = from;
    }

    @Override
    public void send(Mail mail) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(mail.to());
        msg.setSubject(mail.subject());
        msg.setText(mail.text());
        sender.send(msg);
    }
}
