package com.example.charactermap.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * 내 컴퓨터·시험용: 실제로 보내지 않고 로그와 파일(app.mail.dir)에 남긴다.
 * 최근 메일 몇 통은 메모리에도 들고 있어서 시험이 링크를 꺼내 쓸 수 있다.
 */
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "log", matchIfMissing = true)
public class LogMailer implements Mailer {
    private static final Logger log = LoggerFactory.getLogger(LogMailer.class);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private final Path dir;
    private final Deque<Mail> recent = new ConcurrentLinkedDeque<>();

    public LogMailer(@Value("${app.mail.dir:}") String dir) {
        this.dir = dir.isBlank() ? null : Path.of(dir);
    }

    @Override
    public void send(Mail mail) {
        log.info("[메일 보내지 않음] to={} subject={}\n{}", mail.to(), mail.subject(), mail.text());
        recent.addFirst(mail);
        while (recent.size() > 50) recent.pollLast();
        if (dir == null) return;
        try {
            Files.createDirectories(dir);
            String body = "To: " + mail.to() + "\nSubject: " + mail.subject() + "\n\n" + mail.text() + "\n";
            Files.writeString(dir.resolve(STAMP.format(LocalDateTime.now()) + ".txt"), body, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("메일 파일을 쓰지 못했어요: {}", e.getMessage());
        }
    }

    /** 최근에 보낸 순서대로. */
    public List<Mail> recent() {
        return new ArrayList<>(recent);
    }
}
