package com.example.charactermap.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.Body;
import software.amazon.awssdk.services.sesv2.model.Content;
import software.amazon.awssdk.services.sesv2.model.Destination;
import software.amazon.awssdk.services.sesv2.model.EmailContent;
import software.amazon.awssdk.services.sesv2.model.Message;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;

/**
 * AWS SES v2 API로 보낸다 (dev·운영).
 * SMTP 대신 SDK를 고른 이유: EC2에 붙은 IAM 역할로 바로 인증돼서 SMTP 비밀번호를 따로 만들어 보관할 필요가 없고,
 * 443(HTTPS)만 쓰고, 실패 이유가 예외로 분명하게 온다.
 * 설정 키만 저장소에 두고 값(발신 주소, 리전)은 Parameter Store(/charactermap/{env}/MAIL_FROM 등)에서 받는다.
 */
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "ses")
public class SesMailer implements Mailer, AutoCloseable {
    private final SesV2Client ses;
    private final String from;

    public SesMailer(@Value("${app.mail.from}") String from, @Value("${app.mail.region}") String region) {
        if (from.isBlank()) throw new IllegalStateException("app.mail.from(MAIL_FROM)이 비어 있어요.");
        this.from = from;
        this.ses = SesV2Client.builder().region(Region.of(region)).build();
    }

    @Override
    public void send(Mail mail) {
        Content subject = Content.builder().data(mail.subject()).charset("UTF-8").build();
        Content text = Content.builder().data(mail.text()).charset("UTF-8").build();
        ses.sendEmail(SendEmailRequest.builder()
                .fromEmailAddress(from)
                .destination(Destination.builder().toAddresses(mail.to()).build())
                .content(EmailContent.builder()
                        .simple(Message.builder().subject(subject).body(Body.builder().text(text).build()).build())
                        .build())
                .build());
    }

    @Override
    public void close() {
        ses.close();
    }
}
