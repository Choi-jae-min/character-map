package com.example.charactermap.mail;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** provider=smtp면 SmtpMailer가 켜지고, 보낸이·받는이·제목·본문이 그대로 담긴 글자 메일을 보낸다. */
@SpringBootTest(properties = {"app.mail.provider=smtp", "app.mail.from=site@gmail.com",
        "spring.datasource.url=jdbc:h2:mem:smtp;DB_CLOSE_DELAY=-1"})
class SmtpMailerTest {
    @MockitoBean JavaMailSender sender;
    @Autowired Mailer mailer;
    @Autowired Outbox outbox;

    @Test
    void sendsPlainMail() {
        assertThat(mailer).isInstanceOf(SmtpMailer.class);
        outbox.send("reader@example.com", "메일 인증", "링크: " + outbox.link("/verify?token=t"));

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(sent.capture());
        SimpleMailMessage msg = sent.getValue();
        assertThat(msg.getFrom()).isEqualTo("site@gmail.com");
        assertThat(msg.getTo()).containsExactly("reader@example.com");
        assertThat(msg.getSubject()).isEqualTo("[등장인물 관계도] 메일 인증");
        assertThat(msg.getText()).isEqualTo("링크: http://localhost:5173/verify?token=t");
    }

    @Test
    void blankFromFails() {
        assertThatThrownBy(() -> new SmtpMailer(mock(JavaMailSender.class), " "))
                .isInstanceOf(IllegalStateException.class);
    }
}
