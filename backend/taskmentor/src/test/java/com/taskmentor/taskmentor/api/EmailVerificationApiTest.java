package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.dto.VerifyEmailResponse.Result;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.service.EmailOutbox;
import com.taskmentor.taskmentor.service.EmailVerification;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmailVerificationApiTest extends IntegrationTest {

    private static final Pattern LINK = Pattern.compile("/verify-email#token=([A-Za-z0-9_-]+)\n");

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private RecordingEmailSender sender;

    @Autowired
    private EmailVerification verification;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void signingUp_logsInUnverified_andSendsOneVerificationEmail() throws Exception {
        String email = uniqueEmail();

        signUp(email).andExpect(status().isCreated()).andExpect(jsonPath("$.emailVerified").value(false));

        login(email, "password123").andExpect(status().isOk()).andExpect(jsonPath("$.emailVerified").value(false));
        List<Email> emails = verificationEmailsTo(email);
        assertEquals(1, emails.size());
        linkIn(emails.get(0));
    }

    @Test
    void aSignUpWhoseEmailCannotBeQueued_leavesNoAccountBehind() throws Exception {
        String email = uniqueEmail();
        jdbc.execute("ALTER TABLE email_outbox ADD CONSTRAINT refuse_one_address CHECK (recipient <> '" + email + "')");
        try {
            int refused = signUp(email).andReturn().getResponse().getStatus();
            assertTrue(refused >= 400, "sign-up answered " + refused);
        } finally {
            jdbc.execute("ALTER TABLE email_outbox DROP CONSTRAINT refuse_one_address");
        }

        signUp(email).andExpect(status().isCreated());
    }

    @Test
    void signingUpWithATakenAddress_sendsNothingMore() throws Exception {
        String email = uniqueEmail();
        signUp(email).andExpect(status().isCreated());

        signUp(email).andExpect(status().isConflict());

        assertEquals(1, verificationEmailsTo(email).size());
    }

    @Test
    void openingTheLinkWhileLoggedIn_verifiesTheEmail() throws Exception {
        Session maya = newUser();

        verify(maya, linkSentTo(maya)).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("VERIFIED"));

        assertVerified(maya, true);
    }

    @Test
    void openingTheLinkWithoutALogin_isRefused_andTheLinkStillWorks() throws Exception {
        Session maya = newUser();
        String link = linkSentTo(maya);

        verify(null, link).andExpect(status().isUnauthorized());

        verify(maya, link).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("VERIFIED"));
    }

    @Test
    void someoneElsesLink_isRefusedWithoutUsingItUp() throws Exception {
        Session ana = newUser();
        Session leo = newUser();
        String anasLink = linkSentTo(ana);

        verify(leo, anasLink).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value(
                "This link is for a different account. Log out, then log in with the address the email was sent to."));

        assertVerified(leo, false);
        verify(leo, linkSentTo(leo)).andExpect(jsonPath("$.result").value("VERIFIED"));
        verify(leo, anasLink).andExpect(status().isConflict());
        assertVerified(ana, false);
        verify(ana, anasLink).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("VERIFIED"));
    }

    @Test
    void aSecondClick_orAnyOtherLink_saysAlreadyVerified() throws Exception {
        Session maya = newUser();
        verification.sendLink(maya.userId(), Instant.now());
        List<Email> emails = verificationEmailsTo(maya.email());
        verify(maya, linkIn(emails.get(0))).andExpect(jsonPath("$.result").value("VERIFIED"));

        for (Email email : emails) {
            verify(maya, linkIn(email)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.result").value("ALREADY_VERIFIED"));
        }
    }

    @Test
    void aMadeUpLink_isRefused() throws Exception {
        Session maya = newUser();

        refused(verify(maya, "bm90LWEtcmVhbC1saW5rLWF0LWFsbC1qdXN0LW1hZGUtdXA"));

        assertVerified(maya, false);
    }

    @Test
    void aLinkStopsWorkingAfterTheHoursItsEmailStates() throws Exception {
        Session maya = newUser();
        Instant asked = Instant.now().plus(Duration.ofHours(2));
        verification.sendLink(maya.userId(), asked);
        Email email = verificationEmailsTo(maya.email(), asked).get(1);
        Matcher stated = Pattern.compile("the link works for (\\d+) hours").matcher(email.body());
        assertTrue(stated.find(), email.body());
        Instant end = asked.plus(Duration.ofHours(Integer.parseInt(stated.group(1))));
        assertEquals(asked.plus(Duration.ofHours(24)), end);

        BadRequestException late = assertThrows(BadRequestException.class,
                () -> verification.verify(maya.userId(), linkIn(email), end));

        assertEquals("This link has expired or was already used.", late.getMessage());
        assertEquals(Result.VERIFIED,
                verification.verify(maya.userId(), linkIn(email), end.minus(Duration.ofMinutes(1))));
    }

    @Test
    void aVerificationLinkCannotResetAPassword_norAResetLinkVerify() throws Exception {
        Session maya = newUser();
        String verifyLink = linkSentTo(maya);
        String resetLink = resetLinkSentTo(maya.email());

        refused(reset(verifyLink, "a-new-password"));
        refused(verify(maya, resetLink));

        login(maya.email(), "password123").andExpect(status().isOk());
        verify(maya, verifyLink).andExpect(jsonPath("$.result").value("VERIFIED"));
        reset(resetLink, "a-new-password").andExpect(status().isNoContent());
    }

    @Test
    void aTokenOutsideTheRules_isRefused() throws Exception {
        Session maya = newUser();

        verify(maya, "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token").value("The link is missing its token"));
        verify(maya, "x".repeat(101)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token").value("The link's token must be at most 100 characters"));
        refused(verify(maya, "x".repeat(100)));
    }

    @Test
    void untilVerified_everythingSaysToVerifyFirst_thenTheSameLoginWorks() throws Exception {
        Session maya = newUser();
        doGet("/api/bookings/student", maya).andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("Verify your email first"));

        verify(maya, linkSentTo(maya)).andExpect(status().isOk());

        doGet("/api/bookings/student", maya).andExpect(status().isOk());
    }

    @Test
    void theStatus_followsVerifying_andNeedsALogin() throws Exception {
        Session maya = newUser();
        assertStatus(maya, false);

        verify(maya, linkSentTo(maya)).andExpect(status().isOk());

        assertStatus(maya, true);
        doGet("/api/auth/email-verification", null).andExpect(status().isUnauthorized());
        sendAnother(null).andExpect(status().isUnauthorized());
    }

    @Test
    void sendingAnother_emailsAWorkingLink_andTheFirstStillWorks() throws Exception {
        for (int clicked : List.of(0, 1)) {
            Session maya = newUser();

            assertEquals("", sendAnother(maya).andExpect(status().isAccepted())
                    .andReturn().getResponse().getContentAsString());

            List<Email> emails = verificationEmailsTo(maya.email());
            assertEquals(2, emails.size());
            verify(maya, linkIn(emails.get(clicked))).andExpect(jsonPath("$.result").value("VERIFIED"));
        }
    }

    @Test
    void theFourthEmailInAnHour_isRefused_andAnHourLaterItIsSent() throws Exception {
        Session maya = newUser();
        sendAnother(maya).andExpect(status().isAccepted());
        sendAnother(maya).andExpect(status().isAccepted());

        sendAnother(maya).andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.detail").value(
                        "We've sent 3 emails in the last hour. Check your spam folder, or try again later."));

        assertEquals(3, verificationEmailsTo(maya.email()).size());
        Instant anHourLater = Instant.now().plus(Duration.ofMinutes(61));
        verification.sendLink(maya.userId(), anHourLater);
        assertEquals(4, verificationEmailsTo(maya.email(), anHourLater).size());
    }

    @Test
    void sendingAnotherOnceVerified_isRefused() throws Exception {
        Session maya = newUser();
        verify(maya, linkSentTo(maya)).andExpect(status().isOk());

        sendAnother(maya).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Your email is already verified."));

        assertEquals(1, verificationEmailsTo(maya.email()).size());
    }

    @Test
    void resettingThePassword_verifiesTheEmail_butOnlyAskingForTheLinkDoesNot() throws Exception {
        Session maya = newUser();
        String verifyLink = linkSentTo(maya);
        String resetLink = resetLinkSentTo(maya.email());
        assertStatus(maya, false);

        reset(resetLink, "a-new-password").andExpect(status().isNoContent());

        Session again = logIn(maya, "a-new-password");
        assertStatus(again, true);
        verify(again, verifyLink).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("ALREADY_VERIFIED"));
    }

    @Test
    void theOwnerOfAnAddress_takesBackAnAccountSomeoneElseMadeWithIt() throws Exception {
        Session leosLogin = newUser();
        String resetLink = resetLinkSentTo(leosLogin.email());
        waitForTheNextSecond();

        reset(resetLink, "anas-password").andExpect(status().isNoContent());

        doGet("/api/bookings/student", leosLogin).andExpect(status().isUnauthorized());
        login(leosLogin.email(), "password123").andExpect(status().isUnauthorized());
        doGet("/api/bookings/student", logIn(leosLogin, "anas-password")).andExpect(status().isOk());
    }

    @Test
    void aSecondClickWhileTheFirstIsStillSaving_saysAlreadyVerified() throws Exception {
        Session maya = newUser();
        String link = linkSentTo(maya);

        MockHttpServletResponse second = duringUncommitted(() -> verify(maya, link),
                new Sql("UPDATE users SET email_verified_at = now() WHERE user_id = ?", maya.userId()),
                new Sql("UPDATE one_time_links SET used_at = now() WHERE user_id = ?", maya.userId())).join();

        assertEquals(200, second.getStatus(), second.getContentAsString());
        assertEquals("ALREADY_VERIFIED", objectMapper.readTree(second.getContentAsString()).get("result").asText());
    }

    @Test
    void verifyingWhileAPasswordResetIsStillSaving_doesNotUndoTheReset() throws Exception {
        Session maya = newUser();
        String link = linkSentTo(maya);

        duringUncommitted(() -> verify(maya, link),
                new Sql("UPDATE users SET password = ?, password_changed_at = now() + interval '1 second' WHERE user_id = ?",
                        passwordEncoder.encode("a-new-password"), maya.userId())).join();

        login(maya.email(), "a-new-password").andExpect(status().isOk());
        login(maya.email(), "password123").andExpect(status().isUnauthorized());
        doGet("/api/auth/email-verification", maya).andExpect(status().isUnauthorized());
    }

    private static void waitForTheNextSecond() throws InterruptedException {
        Thread.sleep(1_000 - Instant.now().toEpochMilli() % 1_000 + 50);
    }

    private Session logIn(Session user, String password) throws Exception {
        String token = body(login(user.email(), password).andExpect(status().isOk())).get("token").asText();
        return new Session(token, user.userId(), user.email());
    }

    private static String uniqueEmail() {
        return "verify." + UUID.randomUUID() + "@example.com";
    }

    private ResultActions signUp(String email) throws Exception {
        return doPost("/api/auth/register", null, Map.of("email", email, "password", "password123", "role", "STUDENT"));
    }

    private ResultActions login(String email, String password) throws Exception {
        return doPost("/api/auth/login", null, Map.of("email", email, "password", password));
    }

    private Session newUser() throws Exception {
        String email = uniqueEmail();
        JsonNode login = body(signUp(email).andExpect(status().isCreated()));
        return new Session(login.get("token").asText(), login.get("userId").asLong(), email);
    }

    private ResultActions verify(Session as, String link) throws Exception {
        return doPost("/api/auth/verify-email", as, Map.of("token", link));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return doPost("/api/auth/reset-password", null, Map.of("token", token, "password", password));
    }

    private String resetLinkSentTo(String address) throws Exception {
        doPost("/api/auth/forgot-password", null, Map.of("email", address)).andExpect(status().isAccepted());
        outbox.sendDue(Instant.now());
        Matcher link = Pattern.compile("/reset-password#token=([A-Za-z0-9_-]+)\n").matcher(sender.sentTo(address).stream()
                .filter(email -> email.subject().equals("Reset your TaskMentor password")).findFirst().orElseThrow().body());
        assertTrue(link.find());
        return link.group(1);
    }

    private void refused(ResultActions request) throws Exception {
        request.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("This link has expired or was already used."));
    }

    private ResultActions sendAnother(Session as) throws Exception {
        return doPost("/api/auth/email-verification", as, Map.of());
    }

    private void assertStatus(Session user, boolean verified) throws Exception {
        doGet("/api/auth/email-verification", user).andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(verified));
    }

    private void assertVerified(Session user, boolean expected) throws Exception {
        login(user.email(), "password123").andExpect(jsonPath("$.emailVerified").value(expected));
    }

    private String linkSentTo(Session user) {
        return linkIn(verificationEmailsTo(user.email()).get(0));
    }

    private List<Email> verificationEmailsTo(String address) {
        return verificationEmailsTo(address, Instant.now());
    }

    private List<Email> verificationEmailsTo(String address, Instant now) {
        outbox.sendDue(now);
        return sender.sentTo(address).stream()
                .filter(email -> email.subject().equals("Verify your email for TaskMentor")).toList();
    }

    private static String linkIn(Email email) {
        Matcher link = LINK.matcher(email.body());
        assertTrue(link.find(), email.body());
        return link.group(1);
    }
}
