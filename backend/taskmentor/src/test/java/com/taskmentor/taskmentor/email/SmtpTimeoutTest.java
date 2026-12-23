package com.taskmentor.taskmentor.email;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class SmtpTimeoutTest extends IntegrationTest {

    @Autowired
    private JavaMailSenderImpl configured;

    @Test
    void aMailServerThatNeverAnswers_failsTheSendInsteadOfHangingIt() throws Exception {
        try (ServerSocket silent = new ServerSocket(0)) {
            Thread.ofVirtual().start(() -> {
                try (Socket ignored = silent.accept()) {
                    Thread.sleep(Duration.ofMinutes(1));
                } catch (Exception closed) {
                }
            });
            JavaMailSenderImpl mail = new JavaMailSenderImpl();
            mail.setJavaMailProperties(configured.getJavaMailProperties());
            mail.setHost("localhost");
            mail.setPort(silent.getLocalPort());
            EmailSender sender = new SmtpEmailSender(mail, "no-reply@taskmentor.example");

            assertTimeoutPreemptively(Duration.ofSeconds(30), () -> assertThrows(MailException.class,
                    () -> sender.send(new Email("maya@college.edu", "Subject", "Body"))));
        }
    }
}
