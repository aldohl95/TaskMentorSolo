package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.service.EmailOutbox;
import com.taskmentor.taskmentor.service.PasswordReset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PasswordResetApiTest extends IntegrationTest {

    private static final Pattern LINK = Pattern.compile("/reset-password#token=([A-Za-z0-9_-]+)\n");

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private RecordingEmailSender sender;

    @Autowired
    private PasswordReset passwordReset;

    @Test
    void aKnownEmail_getsOneEmailWhoseLinkSetsANewPassword() throws Exception {
        Session maya = register("STUDENT");

        askForLink(maya.email()).andExpect(status().isAccepted());
        List<Email> emails = resetEmailsTo(maya);
        assertEquals(1, emails.size());

        reset(linkIn(emails.get(0)), "a-new-password").andExpect(status().isNoContent());

        login(maya.email(), "a-new-password").andExpect(status().isOk());
        login(maya.email(), "password123").andExpect(status().isUnauthorized());
    }

    @Test
    void anUnknownEmail_getsTheSameEmptyAnswer_andNoEmailGoesOut() throws Exception {
        Session maya = register("STUDENT");
        String nobody = "nobody." + UUID.randomUUID() + "@example.com";

        String known = askForLink(maya.email()).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String unknown = askForLink(nobody).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertEquals("", known);
        assertEquals(known, unknown);
        outbox.sendDue(Instant.now());
        assertEquals(List.of(), sender.sentTo(nobody));
    }

    @Test
    void theFourthLinkWithinAnHour_isNotSent_butTheAnswerIsTheSame_andAnHourLaterItIs() throws Exception {
        Session maya = register("STUDENT");
        for (int i = 0; i < 3; i++) {
            askForLink(maya.email()).andExpect(status().isAccepted());
        }

        String fourth = askForLink(maya.email()).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        assertEquals("", fourth);
        assertEquals(3, resetEmailsTo(maya).size());
        passwordReset.requestLink(maya.email(), Instant.now().plus(Duration.ofMinutes(61)));
        assertEquals(4, resetEmailsTo(maya, Instant.now().plus(Duration.ofMinutes(61))).size());
    }

    @Test
    void aLinkWorksOnce_andAResetUsesUpEveryOtherResetLink() throws Exception {
        Session maya = register("STUDENT");
        askForLink(maya.email()).andExpect(status().isAccepted());
        askForLink(maya.email()).andExpect(status().isAccepted());
        List<Email> emails = resetEmailsTo(maya);
        String first = linkIn(emails.get(0));
        String second = linkIn(emails.get(1));

        reset(second, "a-new-password").andExpect(status().isNoContent());

        refused(reset(second, "another-password"));
        refused(reset(first, "another-password"));
        login(maya.email(), "a-new-password").andExpect(status().isOk());
    }

    @Test
    void aLinkStopsWorkingAfterTheMinutesItsEmailStates() throws Exception {
        Session maya = register("STUDENT");
        Instant asked = Instant.now();
        passwordReset.requestLink(maya.email(), asked);
        Email email = resetEmailsTo(maya).get(0);
        String link = linkIn(email);
        Matcher stated = Pattern.compile("the link works for (\\d+) minutes").matcher(email.body());
        assertTrue(stated.find(), email.body());
        int minutes = Integer.parseInt(stated.group(1));
        assertEquals(60, minutes);

        BadRequestException late = assertThrows(BadRequestException.class,
                () -> passwordReset.reset(link, "a-new-password", asked.plus(Duration.ofMinutes(minutes))));

        assertEquals("This link has expired or was already used.", late.getMessage());
        passwordReset.reset(link, "a-new-password", asked.plus(Duration.ofMinutes(minutes - 1)));
        login(maya.email(), "a-new-password").andExpect(status().isOk());
    }

    @Test
    void aMadeUpLink_isRefused() throws Exception {
        refused(reset("bm90LWEtcmVhbC1saW5rLWF0LWFsbC1qdXN0LW1hZGUtdXA", "a-new-password"));
    }

    @Test
    void aReset_logsOutEveryEarlierLogin_andANewLoginWorks() throws Exception {
        Session maya = register("STUDENT");
        doGet("/api/bookings/student", maya).andExpect(status().isOk());
        askForLink(maya.email()).andExpect(status().isAccepted());
        String link = linkIn(resetEmailsTo(maya).get(0));
        waitForTheNextSecond();

        reset(link, "a-new-password").andExpect(status().isNoContent());

        doGet("/api/bookings/student", maya).andExpect(status().isUnauthorized());
        String token = body(login(maya.email(), "a-new-password")).get("token").asText();
        doGet("/api/bookings/student", new Session(token, maya.userId(), maya.email())).andExpect(status().isOk());
    }

    @Test
    void aReset_emailsThatThePasswordWasChanged() throws Exception {
        Session maya = register("STUDENT");
        askForLink(maya.email()).andExpect(status().isAccepted());

        reset(linkIn(resetEmailsTo(maya).get(0)), "a-new-password").andExpect(status().isNoContent());

        outbox.sendDue(Instant.now());
        assertEquals(1, sender.sentTo(maya.email()).stream()
                .filter(email -> email.subject().equals("Your TaskMentor password was changed")).count());
    }

    @Test
    void aSecondClickWhileTheFirstIsStillSaving_isRefused_onceTheFirstCommits() throws Exception {
        Session maya = register("STUDENT");
        askForLink(maya.email()).andExpect(status().isAccepted());
        String link = linkIn(resetEmailsTo(maya).get(0));

        MockHttpServletResponse second = duringUncommitted(() -> reset(link, "the-second-password"),
                new Sql("UPDATE one_time_links SET used_at = now() WHERE user_id = ?", maya.userId())).join();

        assertEquals(400, second.getStatus());
        login(maya.email(), "password123").andExpect(status().isOk());
    }

    @Test
    void aPasswordOrTokenOutsideTheRules_isRefused_andTheLinkStillWorks() throws Exception {
        Session maya = register("STUDENT");
        askForLink(maya.email()).andExpect(status().isAccepted());
        String link = linkIn(resetEmailsTo(maya).get(0));

        reset(link, "x".repeat(5)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        reset(link, "x".repeat(73)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        refused(reset("x".repeat(100), "a-new-password"));
        reset("x".repeat(101), "a-new-password").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token").exists());
        reset("", "a-new-password").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.token").exists());

        reset(link, "x".repeat(72)).andExpect(status().isNoContent());
        login(maya.email(), "x".repeat(72)).andExpect(status().isOk());
    }

    @Test
    void anEmailOutsideTheRules_isRefused() throws Exception {
        askForLink("not-an-email").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        askForLink("").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        askForLink(emailOfLength(256)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Email must be at most 255 characters"));
        askForLink(emailOfLength(255)).andExpect(status().isAccepted());
    }

    private static String emailOfLength(int length) {
        String labels = "x".repeat(63) + "." + "x".repeat(63) + "." + "x".repeat(63) + ".";
        return "m@" + labels + "x".repeat(length - 2 - labels.length() - 4) + ".com";
    }

    @Test
    void twoResetsWithTheSameLinkAtOnce_exactlyOneSucceeds() throws Exception {
        Session maya = register("STUDENT");
        askForLink(maya.email()).andExpect(status().isAccepted());
        String link = linkIn(resetEmailsTo(maya).get(0));

        List<CompletableFuture<Integer>> clicks = List.of("first-password", "second-password").stream()
                .map(password -> CompletableFuture.supplyAsync(() -> statusOf(() -> reset(link, password)))).toList();

        List<Integer> statuses = clicks.stream().map(CompletableFuture::join).sorted().toList();
        assertEquals(List.of(204, 400), statuses);
    }

    private static int statusOf(Callable<ResultActions> request) {
        try {
            return request.call().andReturn().getResponse().getStatus();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void waitForTheNextSecond() throws InterruptedException {
        Thread.sleep(1_000 - Instant.now().toEpochMilli() % 1_000 + 50);
    }

    private void refused(ResultActions reset) throws Exception {
        assertEquals("This link has expired or was already used.",
                body(reset.andExpect(status().isBadRequest())).get("detail").asText());
    }

    private ResultActions askForLink(String email) throws Exception {
        return doPost("/api/auth/forgot-password", null, Map.of("email", email));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return doPost("/api/auth/reset-password", null, Map.of("token", token, "password", password));
    }

    private ResultActions login(String email, String password) throws Exception {
        return doPost("/api/auth/login", null, Map.of("email", email, "password", password));
    }

    private List<Email> resetEmailsTo(Session user) {
        return resetEmailsTo(user, Instant.now());
    }

    private List<Email> resetEmailsTo(Session user, Instant now) {
        outbox.sendDue(now);
        return sender.sentTo(user.email()).stream()
                .filter(email -> email.subject().equals("Reset your TaskMentor password")).toList();
    }

    private static String linkIn(Email email) {
        Matcher link = LINK.matcher(email.body());
        assertTrue(link.find(), email.body());
        return link.group(1);
    }
}
