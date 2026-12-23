package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.dto.AuthResponse;
import com.taskmentor.taskmentor.dto.LoginRequest;
import com.taskmentor.taskmentor.exception.TooManyRequestsException;
import com.taskmentor.taskmentor.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class LoginLimitApiTest extends IntegrationTest {

    private static final String RIGHT = "password123";
    private static final String WRONG = "not-the-password";

    @Autowired
    private AuthService authService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void afterFiveWrongPasswords_evenTheRightOneIsRefused_withTheMinutesLeft() throws Exception {
        String maya = register("STUDENT").email();

        block(maya);

        login(maya, RIGHT).andExpect(status().isTooManyRequests())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Too many wrong passwords for this email. "
                        + "Try again in 15 minutes, or reset your password."));
    }

    @Test
    void theWait_endsFifteenMinutesAfterTheFifthTry_andTryingDoesNotExtendIt() throws Exception {
        String maya = register("STUDENT").email();
        Instant first = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Instant fifth = first.plus(Duration.ofMinutes(10));
        for (int i = 0; i < 4; i++) {
            wrongPasswordAt(first, maya);
        }
        wrongPasswordAt(fifth, maya);

        assertBlockedAt(fifth.plusSeconds(1), maya, "15 minutes");
        assertBlockedAt(fifth.plus(Duration.ofMinutes(3)), maya, "12 minutes");
        assertBlockedAt(fifth.plus(Duration.ofMinutes(3)).plusSeconds(1), maya, "12 minutes");
        assertBlockedAt(fifth.plus(Duration.ofMinutes(14)), maya, "1 minute");
        assertBlockedAt(fifth.plus(Duration.ofMinutes(15)).minusMillis(1), maya, "1 minute");

        Instant over = fifth.plus(Duration.ofMinutes(15));
        for (int i = 0; i < 5; i++) {
            wrongPasswordAt(over, maya);
        }
        assertBlockedAt(over, maya, "15 minutes");
    }

    @Test
    void theFifteenMinutesForFiveTries_startAtTheFirstWrongPassword() throws Exception {
        String maya = register("STUDENT").email();
        Instant first = Instant.now().truncatedTo(ChronoUnit.MICROS);
        for (int minute : List.of(0, 5, 10, 14)) {
            wrongPasswordAt(first.plus(Duration.ofMinutes(minute)), maya);
        }

        Instant later = first.plus(Duration.ofMinutes(15));
        for (int i = 0; i < 5; i++) {
            wrongPasswordAt(later, maya);
        }

        assertBlockedAt(later, maya, "15 minutes");
    }

    @Test
    void aTryOvertakenByTheFifth_isToldFifteenMinutes_notSixteen() throws Exception {
        String maya = register("STUDENT").email();
        Instant overtaken = Instant.now().truncatedTo(ChronoUnit.MICROS);
        for (int i = 0; i < 5; i++) {
            wrongPasswordAt(overtaken.plusMillis(5), maya);
        }

        assertBlockedAt(overtaken, maya, "15 minutes");
    }

    @Test
    void aSuccessfulLogin_startsTheCountAgain() throws Exception {
        String maya = register("STUDENT").email();
        for (int i = 0; i < 4; i++) {
            wrongPassword(login(maya, WRONG));
        }
        login(maya, RIGHT).andExpect(status().isOk());

        for (int i = 0; i < 4; i++) {
            wrongPassword(login(maya, WRONG));
        }
        login(maya, RIGHT).andExpect(status().isOk());
    }

    @Test
    void anEmailWithNoAccount_getsTheSameAnswers() throws Exception {
        String nobody = uniqueEmail();

        block(nobody);

        login(nobody, WRONG).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value("Too many wrong passwords for this email. "
                        + "Try again in 15 minutes, or reset your password."));
    }

    @Test
    void capitalsAndSpacesShareOneCount_andOtherEmailsAreNotAffected() throws Exception {
        String maya = register("STUDENT").email();
        String leo = register("STUDENT").email();
        for (int i = 0; i < 5; i++) {
            wrongPassword(login(i % 2 == 0 ? maya : " " + maya.toUpperCase() + " ", WRONG));
        }

        login(maya, RIGHT).andExpect(status().isTooManyRequests());
        login(leo, RIGHT).andExpect(status().isOk());
    }

    @Test
    void twentyGuessesAtTheSameMoment_getFivePasswordChecks() throws Exception {
        String maya = register("STUDENT").email();
        CyclicBarrier start = new CyclicBarrier(20);
        List<Future<Integer>> guesses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) {
                guesses.add(pool.submit(() -> {
                    start.await();
                    return login(maya, WRONG).andReturn().getResponse().getStatus();
                }));
            }
        }

        List<Integer> answers = new ArrayList<>();
        for (Future<Integer> guess : guesses) {
            answers.add(guess.get());
        }
        assertEquals(5, Collections.frequency(answers, 401), answers.toString());
        assertEquals(15, Collections.frequency(answers, 429), answers.toString());
    }

    @Test
    void aRequestThatIsNotARealTry_doesNotCount() throws Exception {
        String maya = register("STUDENT").email();
        for (int i = 0; i < 5; i++) {
            login(maya, "").andExpect(status().isBadRequest());
        }

        login(maya, RIGHT).andExpect(status().isOk());
    }

    @Test
    void anEmailTooLongForAnyAccount_isAFieldError() throws Exception {
        String upToTheLastPart = "a".repeat(64) + "@" + ("b".repeat(61) + ".").repeat(3);
        String longest = upToTheLastPart + "c".repeat(255 - upToTheLastPart.length());
        wrongPassword(login(longest, WRONG));

        login(longest + "c", WRONG).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Email must be at most 255 characters"));
    }

    @Test
    void aLoginThatIsAlreadyOpen_keepsWorkingWhileTheEmailIsBlocked() throws Exception {
        Session maya = register("STUDENT");
        block(maya.email());
        login(maya.email(), RIGHT).andExpect(status().isTooManyRequests());

        doGet("/api/bookings/student", maya).andExpect(status().isOk());
    }

    @Test
    void resettingThePassword_endsTheWait_butOnlyAskingForTheLinkDoesNot() throws Exception {
        String maya = register("STUDENT").email();
        block(maya);

        String link = resetLinkSentTo(maya);
        login(maya, RIGHT).andExpect(status().isTooManyRequests());

        reset(link, "a-new-password").andExpect(status().isNoContent());
        login(maya, "a-new-password").andExpect(status().isOk());
    }

    @Test
    void aResetThatFails_leavesTheWaitInPlace() throws Exception {
        String maya = register("STUDENT").email();
        block(maya);
        String link = resetLinkSentTo(maya);

        jdbc.execute("ALTER TABLE email_outbox ADD CONSTRAINT refuse_one_address "
                + "CHECK (recipient <> '" + maya + "') NOT VALID");
        try {
            int refused = reset(link, "a-new-password").andReturn().getResponse().getStatus();
            assertTrue(refused >= 400, "the reset answered " + refused);
        } finally {
            jdbc.execute("ALTER TABLE email_outbox DROP CONSTRAINT refuse_one_address");
        }

        login(maya, RIGHT).andExpect(status().isTooManyRequests());
    }

    @Test
    void theFifthTry_isLoggedOnce_withoutTheEmail(CapturedOutput output) throws Exception {
        String maya = register("STUDENT").email();
        for (int i = 0; i < 4; i++) {
            wrongPassword(login(maya, WRONG));
        }
        assertEquals(0, loggedLimits(output));

        wrongPassword(login(maya, WRONG));
        login(maya, WRONG).andExpect(status().isTooManyRequests());

        assertEquals(1, loggedLimits(output));
        assertFalse(output.getOut().contains(maya), "the email reached the log");
    }

    private static String uniqueEmail() {
        return "limit." + UUID.randomUUID() + "@example.com";
    }

    private void block(String email) throws Exception {
        for (int i = 0; i < 5; i++) {
            wrongPassword(login(email, WRONG));
        }
    }

    private static long loggedLimits(CapturedOutput output) {
        return output.getOut().lines().filter(line -> line.contains("WARN") && line.contains("Login limit reached")).count();
    }

    private AuthResponse loginAt(Instant now, String email, String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword(password);
        return authService.login(request, now);
    }

    private void wrongPasswordAt(Instant now, String email) {
        assertThrows(BadCredentialsException.class, () -> loginAt(now, email, WRONG));
    }

    private void assertBlockedAt(Instant now, String email, String left) {
        TooManyRequestsException refused = assertThrows(TooManyRequestsException.class, () -> loginAt(now, email, RIGHT));
        assertEquals("Too many wrong passwords for this email. Try again in " + left + ", or reset your password.",
                refused.getMessage());
    }

    private static void wrongPassword(ResultActions login) throws Exception {
        login.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }
}
