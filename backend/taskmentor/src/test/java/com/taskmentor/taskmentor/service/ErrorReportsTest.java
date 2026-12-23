package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.dto.ErrorReportRequest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.enums.ErrorReportKind;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(OutputCaptureExtension.class)
class ErrorReportsTest extends IntegrationTest {

    private static final Instant NOON = Instant.parse("2026-12-23T20:00:00Z");
    private static final Duration A_DAY = Duration.ofDays(1);

    @Autowired
    private ErrorReports errorReports;

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private RecordingEmailSender sender;

    @Autowired
    private JdbcTemplate jdbc;

    @Value("${error-reports.email}")
    private String owner;

    private int sentBefore;

    @BeforeEach
    void noProblemsYet() {
        jdbc.update("DELETE FROM error_reports");
        jdbc.update("DELETE FROM email_outbox WHERE recipient = ?", owner);
        sentBefore = sender.sentTo(owner).size();
    }

    @Test
    void aNewProblem_isEmailedOnce_withEverythingNeededToFindIt() {
        errorReports.record(crash(1), NOON);
        errorReports.record(crash(1), NOON.plusSeconds(60));

        List<Email> emails = ownerEmails();
        assertEquals(1, emails.size());
        assertEquals("TaskMentor problem: TypeError at /dashboard/bookings", emails.get(0).subject());
        assertEquals("""
                A page crashed.

                Where: /dashboard/bookings
                Error: TypeError
                When: Wednesday, Dec 23, 12:00 PM (Pacific Time)
                Who: STUDENT, Chrome 143
                Version: 16a521c

                To see the lines of code, check out that version and run this in frontend:
                npm run trace -- index-BBSKswfv.js:1:1 index-BBSKswfv.js:12:9

                This problem is emailed once. Its count is in the error_reports table.

                TaskMentor
                """, emails.get(0).body());
    }

    @Test
    void aServerError_andAWrongReply_sayWhatWentWrong() {
        errorReports.record(new ErrorReportRequest(ErrorReportKind.SERVER_ERROR, "AxiosError", "POST /bookings/:id/cancel",
                503, null, null, "unknown", "Safari 26", "MENTOR"), NOON);
        errorReports.record(new ErrorReportRequest(ErrorReportKind.WRONG_REPLY, "ZodError", "GET /bookings/student",
                null, List.of("[]/startsAt", "[]/mentor/standing"), null, "16a521c", "Safari 26", "STUDENT"), NOON);
        errorReports.record(new ErrorReportRequest(ErrorReportKind.UNCAUGHT, "RangeError", "/login",
                null, null, List.of("index-BBSKswfv.js:1:1"), "16a521c", "Safari 26", "SIGNED_OUT"), NOON);

        List<String> bodies = ownerEmails().stream().map(Email::body).toList();
        assertEquals(3, bodies.size());
        String serverError = bodies.stream().filter(body -> body.contains("AxiosError")).findFirst().orElseThrow();
        assertTrue(serverError.startsWith("The server failed to answer a request."), serverError);
        assertTrue(serverError.contains("Status: 503\n"), serverError);
        assertTrue(serverError.contains("The full error is in the server log at that time."), serverError);
        assertFalse(serverError.contains("npm run trace"), serverError);
        String wrongReply = bodies.stream().filter(body -> body.contains("ZodError")).findFirst().orElseThrow();
        assertTrue(wrongReply.startsWith("The server's reply wasn't what the page expected."), wrongReply);
        assertTrue(wrongReply.contains("Wrong fields: []/startsAt, []/mentor/standing\n"), wrongReply);
        assertFalse(wrongReply.contains("Status:"), wrongReply);
        String uncaught = bodies.stream().filter(body -> body.contains("RangeError")).findFirst().orElseThrow();
        assertTrue(uncaught.startsWith("An error on a page wasn't handled."), uncaught);
    }

    @Test
    void onlyTheFirstTenNewProblemsInADay_areEmailed_andTheTenthSaysSo() {
        for (int i = 1; i <= 12; i++) {
            errorReports.record(crash(i), NOON.plusSeconds(i));
        }

        List<Email> emails = ownerEmails();
        assertEquals(10, emails.size());
        assertEquals(1, emails.stream().filter(email -> email.body().contains(
                "This is the last email for now: 10 new problems in 24 hours. Later ones are only in the "
                        + "error_reports table, which takes 50 in 24 hours.")).count());
        assertTrue(emails.stream().filter(email -> email.body().contains("last email"))
                .allMatch(email -> email.body().contains("index-BBSKswfv.js:10:1")));
        assertEquals(12, problems());

        errorReports.record(crash(13), NOON.plusSeconds(3).plus(A_DAY));
        assertEquals(11, ownerEmails().size());
    }

    @Test
    void oldProblemsSeenAgainToday_doNotUseUpTodaysEmails() {
        for (int i = 1; i <= 10; i++) {
            errorReports.record(crash(i), NOON.minus(A_DAY));
            errorReports.record(crash(i), NOON);
        }

        errorReports.record(crash(11), NOON.plusSeconds(1));

        assertEquals(11, ownerEmails().size());
    }

    @Test
    void afterFiftyNewProblemsInADay_onlyKnownOnesCount_untilThereIsRoomAgain(CapturedOutput output) {
        for (int i = 1; i <= 50; i++) {
            errorReports.record(crash(i), NOON.plusSeconds(i));
        }

        assertEquals(1, loggedLimits(output));

        Instant justBefore = NOON.plusSeconds(1).plus(A_DAY).minusMillis(1);
        errorReports.record(crash(51), justBefore);
        errorReports.record(crash(50), justBefore);
        assertEquals(50, problems());
        assertEquals(2, jdbc.queryForObject("SELECT max(times_seen) FROM error_reports", Integer.class));
        assertEquals(1, loggedLimits(output));

        errorReports.record(crash(51), justBefore.plusMillis(1));
        errorReports.record(crash(52), justBefore.plusMillis(1));
        assertEquals(51, problems());
    }

    @Test
    void problemsAreDeletedThirtyDaysAfterTheyWereLastSeen_andNotBefore() {
        Instant monthAgo = NOON.minus(Duration.ofDays(30));
        errorReports.record(crash(1), monthAgo);
        errorReports.record(crash(2), monthAgo.minusSeconds(1));
        errorReports.record(crash(2), monthAgo.plusSeconds(1));

        errorReports.deleteOld(NOON);

        assertEquals(List.of("index-BBSKswfv.js:2:1 index-BBSKswfv.js:12:9"),
                jdbc.queryForList("SELECT positions FROM error_reports", String.class));
    }

    @Test
    void withNoOwnerAddress_problemsAreSaved_andStartupSaysNobodyIsTold(CapturedOutput output) {
        ErrorReports nobodyToTell = new ErrorReports(entityManager, outbox, " ", "http://localhost:5173",
                ZoneId.of("America/Los_Angeles"));

        transaction.executeWithoutResult(status -> nobodyToTell.record(crash(1), NOON));

        assertEquals(1, problems());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE btrim(recipient) = ''", Integer.class));
        assertEquals(1, output.getOut().lines().filter(line -> line.contains("ERROR_REPORTS_EMAIL is not set")).count());
    }

    private static long loggedLimits(CapturedOutput output) {
        return output.getOut().lines().filter(line -> line.contains("50 new frontend problems in 24 hours")).count();
    }

    private int problems() {
        return jdbc.queryForObject("SELECT count(*) FROM error_reports", Integer.class);
    }

    private List<Email> ownerEmails() {
        outbox.sendDue(Instant.now().plus(Duration.ofDays(365)));
        List<Email> sent = sender.sentTo(owner);
        return sent.subList(sentBefore, sent.size());
    }

    private static ErrorReportRequest crash(int line) {
        return new ErrorReportRequest(ErrorReportKind.CRASH, "TypeError", "/dashboard/bookings", null, null,
                List.of("index-BBSKswfv.js:" + line + ":1", "index-BBSKswfv.js:12:9"), "16a521c", "Chrome 143", "STUDENT");
    }
}
