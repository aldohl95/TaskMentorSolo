package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.enums.LinkPurpose;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

@Component
public class AccountEmails {

    private final EmailText text;

    public AccountEmails(@Value("${app.url}") String appUrl, @Value("${campus.timezone}") ZoneId campusZone) {
        this.text = new EmailText(appUrl, campusZone);
    }

    public Email resetLink(String to, String token) {
        return email(to, "Reset your TaskMentor password", List.of(
                "Someone asked to reset the password for " + to + ".",
                "Set a new password here (the link works for "
                        + LinkPurpose.PASSWORD_RESET.lifetime().toMinutes() + " minutes and only once):\n"
                        + text.page("/reset-password#token=" + token),
                "If you didn't ask, ignore this email. Your password stays the same."));
    }

    public Email passwordChanged(String to, Instant at) {
        return email(to, "Your TaskMentor password was changed", List.of(
                "The password for " + to + " was changed on " + text.when(at) + ".",
                "If this wasn't you, reset it again from the login page:\n" + text.page("/login")));
    }

    public Email verifyLink(String to, String token) {
        return email(to, "Verify your email for TaskMentor", List.of(
                "Someone signed up for TaskMentor with " + to + ".",
                "Open this link and log in to verify the address (the link works for "
                        + LinkPurpose.VERIFY_EMAIL.lifetime().toHours() + " hours and only once):\n"
                        + text.page("/verify-email#token=" + token),
                "If this wasn't you, ignore this email. The account can't be used until the address is verified."));
    }

    private static Email email(String to, String subject, List<String> paragraphs) {
        return new Email(to, subject, EmailText.paragraphs(paragraphs) + EmailText.SIGN_OFF);
    }
}
