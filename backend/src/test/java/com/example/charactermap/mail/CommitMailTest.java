package com.example.charactermap.mail;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** 메일은 DB 일이 커밋된 뒤에만 나간다: 롤백되면 보내지 않고, 커밋되면 보낸다. */
@SpringBootTest
class CommitMailTest {
    @Autowired Outbox outbox;
    @Autowired LogMailer mailer;
    @Autowired PlatformTransactionManager tm;

    @Test
    void rolledBackSendsNothing() {
        String to = "rollback-" + System.nanoTime() + "@example.com";
        new TransactionTemplate(tm).executeWithoutResult(tx -> {
            outbox.send(to, "시험", "본문");
            tx.setRollbackOnly();
        });
        assertThat(sentTo(to)).isFalse();
    }

    @Test
    void committedSendsAfterCommit() {
        String to = "commit-" + System.nanoTime() + "@example.com";
        new TransactionTemplate(tm).executeWithoutResult(tx -> {
            outbox.send(to, "시험", "본문");
            assertThat(sentTo(to)).as("커밋 전에는 보내지 않는다").isFalse();
        });
        assertThat(sentTo(to)).isTrue();
    }

    private boolean sentTo(String to) {
        return mailer.recent().stream().anyMatch(m -> m.to().equals(to));
    }
}
