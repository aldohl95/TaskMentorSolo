package com.taskmentor.taskmentor.email;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SmtpEmailSenderTest {

    private static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:v1.27")
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/livez").forPort(8025));

    @BeforeAll
    static void start() {
        MAILPIT.start();
    }

    @AfterAll
    static void stop() {
        MAILPIT.stop();
    }

    private static JsonNode get(String path) throws Exception {
        String url = "http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025) + path;
        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
        return new ObjectMapper().readTree(response.body());
    }

    @Test
    void sendsAPlainTextEmailFromTheNoReplyAddress() throws Exception {
        JavaMailSenderImpl mail = new JavaMailSenderImpl();
        mail.setHost(MAILPIT.getHost());
        mail.setPort(MAILPIT.getMappedPort(1025));
        mail.setDefaultEncoding("UTF-8");
        EmailSender sender = new SmtpEmailSender(mail, "no-reply@taskmentor.example");

        sender.send(new Email("maya@college.edu", "Ana Lopez moved your session", "Hi Maya,\n\nNow: Thursday\n"));

        JsonNode summary = get("/api/v1/messages").get("messages").get(0);
        assertEquals("no-reply@taskmentor.example", summary.get("From").get("Address").asText());
        assertEquals("maya@college.edu", summary.get("To").get(0).get("Address").asText());
        assertEquals("Ana Lopez moved your session", summary.get("Subject").asText());
        JsonNode message = get("/api/v1/message/" + summary.get("ID").asText());
        assertEquals("Hi Maya,\r\n\r\nNow: Thursday\r\n", message.get("Text").asText());
        assertEquals("", message.get("HTML").asText());
    }
}
