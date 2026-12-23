package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ErrorReportApiTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Value("${error-reports.email}")
    private String owner;

    @BeforeEach
    void noProblemsYet() {
        jdbc.update("DELETE FROM error_reports");
    }

    @Test
    void anyoneCanReportAProblem_andIsToldNothingBack() throws Exception {
        accepted(null, crash());
        accepted(register("MENTOR"), crash());
        accepted(registerUnverified("STUDENT"), crash());

        Map<String, Object> saved = jdbc.queryForMap("SELECT kind, error_type, place, status, fields, positions, version, "
                + "browser, role, times_seen FROM error_reports");
        Map<String, Object> expected = new HashMap<>(Map.of("kind", "CRASH", "error_type", "TypeError",
                "place", "/dashboard/bookings", "fields", "",
                "positions", "index-BBSKswfv.js:78:48668 index-BBSKswfv.js:12:9", "version", "16a521c",
                "browser", "Chrome 143", "role", "STUDENT", "times_seen", 3));
        expected.put("status", null);
        assertEquals(expected, saved);
    }

    @Test
    void aDifferentProblem_getsItsOwnRow_butADifferentBrowserOrRoleDoesNot() throws Exception {
        accepted(null, crash());

        accepted(null, crash("browser", "Firefox 140"));
        accepted(null, crash("role", "SIGNED_OUT"));
        accepted(null, crash("positions", List.of("index-BBSKswfv.js:78:48668")));
        assertEquals(List.of(4), timesSeen());

        accepted(null, crash("kind", "UNCAUGHT"));
        accepted(null, crash("errorType", "RangeError"));
        accepted(null, crash("place", "/login"));
        accepted(null, crash("version", "e2109eb"));
        accepted(null, crash("positions", List.of("index-BBSKswfv.js:78:48669")));
        accepted(null, serverError(500));
        accepted(null, serverError(503));
        accepted(null, wrongReply("startsAt"));
        accepted(null, wrongReply("endsAt"));
        assertEquals(List.of(4, 1, 1, 1, 1, 1, 1, 1, 1, 1), timesSeen());
    }

    @Test
    void theSameNewProblem_sentTwentyTimesAtOnce_isOneRow() throws Exception {
        int emailsBefore = emailsToTheOwner();

        atOnce(20, i -> crash());

        assertEquals(List.of(20), timesSeen());
        assertEquals(1, emailsToTheOwner() - emailsBefore);
    }

    @Test
    void sixtyNewProblemsAtOnce_saveFifty_andEmailTen() throws Exception {
        int emailsBefore = emailsToTheOwner();

        atOnce(60, i -> crash("positions", List.of("index-BBSKswfv.js:" + i + ":1")));

        assertEquals(50, timesSeen().size());
        assertEquals(10, emailsToTheOwner() - emailsBefore);
    }

    @ParameterizedTest
    @MethodSource("unacceptable")
    void anythingOutsideTheAgreedShape_isRefused_andNothingIsKept(Map<String, Object> report) throws Exception {
        doPost("/api/error-reports", null, report).andExpect(status().isBadRequest());

        assertEquals(List.of(), timesSeen());
    }

    static Stream<Map<String, Object>> unacceptable() {
        String position = "index-BBSKswfv.js:78:48668";
        return Stream.of(
                Map.of(),
                crash("kind", null),
                crash("kind", "GOSSIP"),
                crash("errorType", null),
                crash("errorType", "Cannot read maya"),
                crash("errorType", "E".repeat(61)),
                crash("place", null),
                crash("place", "dashboard"),
                crash("place", "/visit evil.com"),
                crash("place", "/evil.com"),
                crash("place", "/bookings/41"),
                crash("place", "/login?email=maya"),
                crash("place", "/reset-password#token"),
                crash("place", "/" + "a".repeat(200)),
                crash("status", 500),
                serverError(499),
                serverError(600),
                wrongReply("maya@college.edu"),
                wrongReply("evil.com"),
                crash("fields", List.of("evil.com")),
                wrongReply("a".repeat(98)),
                wrongReply("a/".repeat(50_000) + "a"),
                crash("fields", Collections.nCopies(11, "startsAt")),
                crash("fields", Collections.singletonList(null)),
                crash("positions", List.of("TypeError: maya@college.edu")),
                crash("positions", List.of("https://evil.com/index.js:1:1")),
                crash("positions", List.of(position + "\nhello")),
                crash("positions", List.of("a".repeat(101) + ".js:1:1")),
                crash("positions", Collections.nCopies(11, position)),
                crash("positions", Collections.singletonList(null)),
                crash("version", null),
                crash("version", "latest"),
                crash("browser", null),
                crash("browser", "Mozilla/5.0 (Macintosh)"),
                crash("role", null),
                crash("role", "OWNER"));
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void everyRoleCanReport(Role role) throws Exception {
        accepted(null, crash("role", role.name()));

        assertEquals(List.of(1), timesSeen());
    }

    @Test
    void anythingExtraInAReport_isNotKept() throws Exception {
        accepted(null, crash("message", "Maya wrote this"));

        assertFalse(jdbc.queryForMap("SELECT * FROM error_reports").toString().contains("Maya"));
    }

    @Test
    void theLongestReportWeAccept_fitsInTheTable() throws Exception {
        Map<String, Object> longest = crash("positions", Collections.nCopies(10, "a".repeat(100) + ".js:123456:1234567"));
        longest.put("errorType", "E".repeat(60));
        longest.put("place", "DELETE /" + "a".repeat(192));
        longest.put("fields", Collections.nCopies(10, "f".repeat(100)));
        longest.put("version", "a".repeat(40));
        longest.put("browser", "Firefox 9999");
        longest.put("role", "SIGNED_OUT");

        accepted(null, longest);
        assertEquals(List.of(1), timesSeen());
    }

    private void atOnce(int count, IntFunction<Map<String, Object>> report) throws Exception {
        CyclicBarrier start = new CyclicBarrier(count);
        List<Future<?>> sent = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(count)) {
            for (int i = 0; i < count; i++) {
                Map<String, Object> body = report.apply(i);
                sent.add(pool.submit(() -> {
                    start.await();
                    accepted(null, body);
                    return null;
                }));
            }
        }
        for (Future<?> each : sent) {
            each.get();
        }
    }

    private int emailsToTheOwner() {
        return jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE recipient = ?", Integer.class, owner);
    }

    private List<Integer> timesSeen() {
        return jdbc.queryForList("SELECT times_seen FROM error_reports ORDER BY report_id", Integer.class);
    }

    private static Map<String, Object> crash(String field, Object value) {
        Map<String, Object> report = crash();
        report.put(field, value);
        return report;
    }

    private static Map<String, Object> serverError(int status) {
        return new HashMap<>(Map.of("kind", "SERVER_ERROR", "errorType", "AxiosError", "place", "POST /bookings/:id/cancel",
                "status", status, "version", "16a521c", "browser", "Safari 26", "role", "STUDENT"));
    }

    private static Map<String, Object> wrongReply(String field) {
        return new HashMap<>(Map.of("kind", "WRONG_REPLY", "errorType", "ZodError", "place", "GET /bookings/student",
                "fields", List.of("[]/" + field), "version", "16a521c", "browser", "Safari 26", "role", "STUDENT"));
    }

    private void accepted(Session as, Map<String, Object> report) throws Exception {
        doPost("/api/error-reports", as, report).andExpect(status().isAccepted()).andExpect(content().string(""));
    }

    private static Map<String, Object> crash() {
        return new HashMap<>(Map.of("kind", "CRASH", "errorType", "TypeError", "place", "/dashboard/bookings",
                "positions", List.of("index-BBSKswfv.js:78:48668", "index-BBSKswfv.js:12:9"),
                "version", "16a521c", "browser", "Chrome 143", "role", "STUDENT"));
    }
}
