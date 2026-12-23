package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountEmailsTest {

    private static final AccountEmails EMAILS = new AccountEmails("https://taskmentor.example", ZoneId.of("America/Los_Angeles"));

    @Test
    void theResetEmail_givesTheLinkWithTheSecretAfterTheHash_andSaysHowLongItWorks() {
        Email email = EMAILS.resetLink("maya@college.edu", "s3cr3t-Value_x");

        assertEquals(new Email("maya@college.edu", "Reset your TaskMentor password", """
                Someone asked to reset the password for maya@college.edu.

                Set a new password here (the link works for 60 minutes and only once):
                https://taskmentor.example/reset-password#token=s3cr3t-Value_x

                If you didn't ask, ignore this email. Your password stays the same.

                TaskMentor
                """), email);
    }

    @Test
    void thePasswordChangedEmail_givesTheTimeOnCampus_andHowToTakeTheAccountBack() {
        Email email = EMAILS.passwordChanged("maya@college.edu", Instant.parse("2027-01-12T23:14:00Z"));

        assertEquals(new Email("maya@college.edu", "Your TaskMentor password was changed", """
                The password for maya@college.edu was changed on Tuesday, Jan 12, 3:14 PM (Pacific Time).

                If this wasn't you, reset it again from the login page:
                https://taskmentor.example/login

                TaskMentor
                """), email);
    }

    @Test
    void theVerificationEmail_saysToLogInAndHowLongTheLinkWorks_andThatIgnoringItIsSafe() {
        Email email = EMAILS.verifyLink("maya@college.edu", "s3cr3t-Value_x");

        assertEquals(new Email("maya@college.edu", "Verify your email for TaskMentor", """
                Someone signed up for TaskMentor with maya@college.edu.

                Open this link and log in to verify the address (the link works for 24 hours and only once):
                https://taskmentor.example/verify-email#token=s3cr3t-Value_x

                If this wasn't you, ignore this email. The account can't be used until the address is verified.

                TaskMentor
                """), email);
    }
}
