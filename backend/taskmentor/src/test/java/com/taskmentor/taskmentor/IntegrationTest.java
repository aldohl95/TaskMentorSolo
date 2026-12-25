package com.taskmentor.taskmentor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.email.TestEmailConfig;
import com.taskmentor.taskmentor.service.EmailOutbox;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base class for tests that exercise the real HTTP API against a real PostgreSQL.
 * One container is shared by every test class (Spring caches the application context, so the
 * datasource URL must stay stable). Tests isolate themselves with unique emails instead of cleanup.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestEmailConfig.class)
public abstract class IntegrationTest {

    private static final AtomicLong COLLEGE_IDS = new AtomicLong(ThreadLocalRandom.current().nextLong(100_000_000L, 900_000_000L));

    private static final Pattern RESET_LINK = Pattern.compile("/reset-password#token=([A-Za-z0-9_-]+)\n");

    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate fixtures;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private EmailOutbox emails;

    @Autowired
    private RecordingEmailSender sentEmails;

    protected static final String PASSWORD = "a-test-password";

    protected static final String OUR_ORIGIN = "http://localhost:5173";

    public record Session(String token, long userId, String email) {
    }

    // ---- request helpers -------------------------------------------------

    protected ResultActions doGet(String url, Session as) throws Exception {
        return mockMvc.perform(authorize(get(url), as));
    }

    protected ResultActions doPost(String url, Session as, Object body) throws Exception {
        return mockMvc.perform(authorize(post(url), as).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected ResultActions doPut(String url, Session as, Object body) throws Exception {
        return mockMvc.perform(authorize(put(url), as).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected ResultActions doDelete(String url, Session as) throws Exception {
        return mockMvc.perform(authorize(delete(url), as));
    }

    protected static MockHttpServletRequestBuilder authorize(MockHttpServletRequestBuilder request, Session as) {
        request.header("Origin", OUR_ORIGIN);
        return as == null ? request : request.cookie(loginCookie(as));
    }

    protected static Cookie loginCookie(Session as) {
        return new Cookie("login", as.token());
    }

    protected static String tokenIn(ResultActions login) {
        return login.andReturn().getResponse().getCookie("login").getValue();
    }

    protected String json(Object body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    protected JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    protected ResultActions signUp(String email) throws Exception {
        return doPost("/api/auth/register", null, Map.of("email", email, "password", PASSWORD, "role", "STUDENT"));
    }

    protected ResultActions login(String email, String password) throws Exception {
        return doPost("/api/auth/login", null, Map.of("email", email, "password", password));
    }

    protected ResultActions reset(String token, String password) throws Exception {
        return doPost("/api/auth/reset-password", null, Map.of("token", token, "password", password));
    }

    protected String resetLinkSentTo(String address) throws Exception {
        doPost("/api/auth/forgot-password", null, Map.of("email", address)).andExpect(status().isAccepted());
        emails.sendDue(Instant.now());
        String email = sentEmails.sentTo(address).stream()
                .filter(sent -> sent.subject().equals("Reset your TaskMentor password")).findFirst().orElseThrow().body();
        Matcher link = RESET_LINK.matcher(email);
        assertTrue(link.find(), email);
        return link.group(1);
    }

    // ---- fixtures --------------------------------------------------------

    protected Session register(String role) throws Exception {
        Session user = registerUnverified(role);
        fixtures.update("UPDATE users SET email_verified_at = now() WHERE user_id = ?", user.userId());
        fixtures.update("DELETE FROM one_time_links WHERE user_id = ?", user.userId());
        fixtures.update("DELETE FROM email_outbox WHERE recipient = ?", user.email());
        return user;
    }

    protected Session registerUnverified(String role) throws Exception {
        String email = role.toLowerCase() + "." + UUID.randomUUID() + "@example.com";
        ResultActions signUp = doPost("/api/auth/register", null,
                Map.of("email", email, "password", PASSWORD, "role", role))
                .andExpect(status().isCreated());
        return new Session(tokenIn(signUp), body(signUp).get("userId").asLong(), email);
    }

    /** Registers a student and saves their profile. Returns the session. */
    protected Session studentWithProfile() throws Exception {
        Session student = register("STUDENT");
        doPut("/api/students/profile", student, Map.of("firstName", "Sam", "lastName", "Student",
                "collegeId", uniqueCollegeId())).andExpect(status().isCreated());
        return student;
    }

    protected Session studentWithoutCollegeId() throws Exception {
        Session student = register("STUDENT");
        doPut("/api/students/profile", student, Map.of("firstName", "Sam", "lastName", "Student"))
                .andExpect(status().isCreated());
        return student;
    }

    protected static String uniqueCollegeId() {
        return String.format("%09d", COLLEGE_IDS.incrementAndGet());
    }

    protected Session admin() throws Exception {
        Session user = register("STUDENT");
        fixtures.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'ADMIN')", user.userId());
        return user;
    }

    public record Mentor(Session session, long mentorId) {
    }

    protected static final Map<String, Object> PROFESSIONAL = Map.of("firstName", "Mia", "lastName", "Mentor",
            "standing", "PROFESSIONAL", "roleTitle", "Engineer", "company", "Acme");

    protected static final ZoneId CAMPUS = ZoneId.of("America/Los_Angeles");

    protected static final Map<String, Object> PEER = Map.of("firstName", "Leo", "lastName", "Peer",
            "standing", "STUDENT", "major", "Mathematics", "gradYear", 2027);

    protected Mentor approvedStudentTutor() throws Exception {
        Session student = studentWithProfile();
        Mentor tutor = new Mentor(student, body(doPut("/api/mentors/profile", student, PEER)).get("mentorId").asLong());
        setApproval(tutor, "APPROVED", null);
        return tutor;
    }

    protected static Map<String, Object> oneDayOfHours(LocalDate day, String from, String to) {
        return Map.of("dayOfWeek", day.getDayOfWeek().name(), "startTime", from, "endTime", to,
                "startDate", day.toString(), "endDate", day.toString(), "slotMinutes", 30, "capacity", 1,
                "mode", "ONLINE", "meetingLink", "https://meet.example.com/leo");
    }

    protected JsonNode publishDropIns(Mentor mentor, long courseId, LocalDate day, String from, String to) throws Exception {
        Map<String, Object> hours = new HashMap<>(oneDayOfHours(day, from, to));
        hours.remove("capacity");
        hours.put("dropIn", true);
        hours.put("courseIds", List.of(courseId));
        return body(doPost("/api/availability", mentor.session(), hours).andExpect(status().isCreated())).get("slots");
    }

    protected Mentor mentorWithProfile() throws Exception {
        Mentor mentor = waitingMentor(PROFESSIONAL);
        setApproval(mentor, "APPROVED", null);
        return mentor;
    }

    protected Mentor waitingMentor(Map<String, Object> profile) throws Exception {
        Session mentor = register("MENTOR");
        JsonNode saved = body(doPut("/api/mentors/profile", mentor, profile).andExpect(status().isCreated()));
        return new Mentor(mentor, saved.get("mentorId").asLong());
    }

    protected void setApproval(Mentor mentor, String approvalStatus, String refusalReason) {
        fixtures.update("UPDATE mentors SET approval_status = ?, refusal_reason = ? WHERE mentor_id = ?",
                approvalStatus, refusalReason, mentor.mentorId());
    }

    protected long createTask(Session mentor) throws Exception {
        return body(doPost("/api/tasks", mentor, Map.of(
                "title", "Resume Review", "description", "I will review your resume",
                "duration", 30, "category", "RESUME_REVIEW"))
                .andExpect(status().isCreated())).get("taskId").asLong();
    }

    protected long createSubject(Session admin, String name) throws Exception {
        return body(doPost("/api/admin/subjects", admin, Map.of("name", name)).andExpect(status().isCreated()))
                .get("subjectId").asLong();
    }

    protected static String uniqueSubject() {
        return "Math " + UUID.randomUUID();
    }

    protected long askForCourse(Mentor mentor, long subjectId, String number) throws Exception {
        return body(doPost("/api/mentors/courses", mentor.session(), Map.of("subjectId", subjectId, "number", number))
                .andExpect(status().isCreated())).get("courseId").asLong();
    }

    protected long approvedCourse(Session admin, Mentor mentor, long subjectId, String number) throws Exception {
        long courseId = askForCourse(mentor, subjectId, number);
        doPost("/api/admin/courses/" + courseId + "/approve", admin, Map.of()).andExpect(status().isOk());
        return courseId;
    }

    protected long tutoringTask(long courseId) {
        return fixtures.queryForObject("SELECT task_id FROM tasks WHERE course_id = ?", Long.class, courseId);
    }

    protected long createBooking(Session student, long slotId, long taskId) throws Exception {
        return bookingWithoutItsEmails(() -> doPost("/api/bookings", student, Map.of("slotId", slotId, "taskId", taskId)));
    }

    protected long createSlot(Mentor mentor, Duration untilStart, String mode, int capacity) {
        return createSlot(mentor, Instant.now().plus(untilStart), mode, capacity);
    }

    protected long createSlot(Mentor mentor, Instant startsAt, String mode, int capacity) {
        boolean online = mode.equals("ONLINE");
        String building = online ? null : "Baker Hall";
        String room = online ? null : "204";
        String link = online ? "https://meet.example.com/abc" : null;
        Long ruleId = fixtures.queryForObject("""
                INSERT INTO availability_rules (mentor_id, day_of_week, start_time, end_time, start_date, end_date,
                    slot_minutes, capacity, mode, building, room, meeting_link, created_at)
                VALUES (?, 'MONDAY', '09:00', '09:30', '2026-01-05', '2026-01-05', 30, ?, ?, ?, ?, ?, now())
                RETURNING rule_id""", Long.class, mentor.mentorId(), capacity, mode, building, room, link);
        return fixtures.queryForObject("""
                INSERT INTO slots (rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, building, room,
                    meeting_link)
                VALUES (?, ?, ?, ?, ?, 'OPEN', ?, ?, ?, ?)
                RETURNING slot_id""", Long.class, ruleId, mentor.mentorId(), Timestamp.from(startsAt),
                Timestamp.from(startsAt.plus(Duration.ofMinutes(30))), capacity, mode, building, room, link);
    }

    protected long createBooking(Session student, long slotId) throws Exception {
        return bookingWithoutItsEmails(() -> doPost("/api/bookings", student, Map.of("slotId", slotId)));
    }

    private long bookingWithoutItsEmails(Callable<ResultActions> book) throws Exception {
        long lastBefore = fixtures.queryForObject("SELECT COALESCE(MAX(email_id), 0) FROM email_outbox", Long.class);
        long bookingId = body(book.call().andExpect(status().isCreated())).get("bookingId").asLong();
        fixtures.update("DELETE FROM email_outbox WHERE email_id > ?", lastBefore);
        return bookingId;
    }

    public record Sql(String statement, Object... args) {
    }

    protected CompletableFuture<Integer> duringAnUncommitted(String change, Mentor mentor,
                                                           Callable<ResultActions> request) {
        return duringUncommitted(request, new Sql("UPDATE mentors SET " + change + " WHERE mentor_id = ?", mentor.mentorId()))
                .thenApply(MockHttpServletResponse::getStatus);
    }

    protected CompletableFuture<MockHttpServletResponse> duringUncommitted(Callable<ResultActions> request,
                                                                          Sql... changes) {
        return transaction.execute(otherRequest -> {
            for (Sql change : changes) {
                fixtures.update(change.statement(), change.args());
            }
            CompletableFuture<MockHttpServletResponse> running = CompletableFuture.supplyAsync(() -> {
                try {
                    return request.call().andReturn().getResponse();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            waitUntilSomeoneIsBlocked();
            return running;
        });
    }

    protected void waitUntilSomeoneIsBlocked() {
        for (int attempt = 0; attempt < 100; attempt++) {
            Integer blocked = fixtures.queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class);
            if (blocked != null && blocked > 0) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("The request never waited for the uncommitted change");
    }

    @BeforeEach
    void ensureContainerRunning() {
        if (!POSTGRES.isRunning()) {
            throw new IllegalStateException("Test Postgres container is not running");
        }
    }
}
