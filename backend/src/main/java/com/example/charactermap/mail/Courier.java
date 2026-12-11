package com.example.charactermap.mail;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Outbox가 맡긴 메일을 DB 일이 커밋된 뒤에만 보낸다. 되돌린(롤백) 일의 메일은 보내지 않는다.
 * 보내기는 메일 전용 스레드에서 해서 SMTP가 느려도 DB 연결·요청을 붙잡지 않는다 (app.mail.async=false면 그 자리에서).
 * 실패해도 요청은 그대로 두고, 받는이·제목·이유를 warn으로 남긴다.
 */
@Component
public class Courier {
    private static final Logger log = LoggerFactory.getLogger(Courier.class);

    private final Mailer mailer;
    private final ExecutorService pool;
    private final Executor executor;

    public Courier(Mailer mailer, @Value("${app.mail.async:true}") boolean async) {
        this.mailer = mailer;
        this.pool = async ? Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "mail");
            t.setDaemon(true);
            return t;
        }) : null;
        this.executor = async ? pool : Runnable::run;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(Mail mail) {
        executor.execute(() -> deliver(mail));
    }

    private void deliver(Mail mail) {
        try {
            mailer.send(mail);
        } catch (RuntimeException e) {
            log.warn("메일을 보내지 못했어요: to={} subject={} 이유={}", mail.to(), mail.subject(), e.toString());
        }
    }

    @PreDestroy
    void close() {
        if (pool != null) pool.shutdown();
    }
}
