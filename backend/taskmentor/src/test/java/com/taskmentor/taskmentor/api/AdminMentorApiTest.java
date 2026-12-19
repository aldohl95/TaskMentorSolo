package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminMentorApiTest extends IntegrationTest {

    private static final Map<String, Object> PEER = Map.of("firstName", "Pat", "lastName", "Peer",
            "standing", "STUDENT", "major", "Mathematics", "gradYear", 2027);
    private static final Map<String, Object> PROFESSOR = Map.of("firstName", "Pat", "lastName", "Peer",
            "standing", "PROFESSOR", "department", "History");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TransactionTemplate transaction;

    private Session admin() throws Exception {
        Session user = register("STUDENT");
        jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'ADMIN')", user.userId());
        return user;
    }

    private static String url(Mentor mentor, String action) {
        return "/api/admin/mentors/" + mentor.mentorId() + "/" + action;
    }

    private ResultActions approve(Session as, Mentor mentor, String standing) throws Exception {
        return doPost(url(mentor, "approve"), as, Map.of("standing", standing));
    }

    private ResultActions refuse(Session as, Mentor mentor, String reason) throws Exception {
        return doPost(url(mentor, "refuse"), as, Map.of("reason", reason));
    }

    private ResultActions changeStanding(Session as, Mentor mentor, String standing) throws Exception {
        return doPut(url(mentor, "standing"), as, Map.of("standing", standing));
    }

    private void assertOwnProfile(Mentor mentor, String field, Object value) throws Exception {
        doGet("/api/mentors/profile", mentor.session()).andExpect(jsonPath("$." + field).value(value));
    }

    @Test
    void onlyAdmins_canUseTheAdminAddresses() throws Exception {
        Mentor mentor = waitingMentor(PEER);

        for (Session someone : new Session[]{studentWithProfile(), mentor.session(), mentorWithProfile().session()}) {
            doGet("/api/admin/mentors?status=WAITING", someone).andExpect(status().isForbidden());
            approve(someone, mentor, "STUDENT").andExpect(status().isForbidden());
            refuse(someone, mentor, "No").andExpect(status().isForbidden());
            changeStanding(someone, mentor, "PROFESSOR").andExpect(status().isForbidden());
        }
        doGet("/api/admin/mentors?status=WAITING", null).andExpect(status().isUnauthorized());
        assertOwnProfile(mentor, "approvalStatus", "WAITING");
    }

    @Test
    void theWaitingList_showsWhoToContact_longestWaitingFirst() throws Exception {
        Mentor later = waitingMentor(PEER);
        Mentor earlier = waitingMentor(PROFESSOR);
        Mentor approved = mentorWithProfile();
        jdbc.update("UPDATE mentors SET submitted_at = now() - interval '3 days' WHERE mentor_id = ?",
                earlier.mentorId());

        String list = doGet("/api/admin/mentors?status=WAITING", admin()).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.mentorId == " + earlier.mentorId() + ")].email")
                        .value(earlier.session().email()))
                .andReturn().getResponse().getContentAsString();

        List<Long> ids = objectMapper.readTree(list).findValues("mentorId").stream().map(id -> id.asLong()).toList();
        assertEquals(List.of(earlier.mentorId(), later.mentorId()),
                ids.stream().filter(List.of(earlier.mentorId(), later.mentorId())::contains).toList());
        assertFalse(ids.contains(approved.mentorId()));
    }

    @Test
    void approving_makesTheMentorPublic_andRecordsWhoDecided() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        Session admin = admin();

        approve(admin, mentor, "STUDENT").andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("APPROVED"));

        doGet("/api/mentors/" + mentor.mentorId() + "/profile", null).andExpect(status().isOk());
        Map<String, Object> review = jdbc.queryForMap(
                "SELECT reviewed_by, reviewed_at FROM mentors WHERE mentor_id = ?", mentor.mentorId());
        assertEquals(admin.userId(), review.get("reviewed_by"));
        assertNotNull(review.get("reviewed_at"));
    }

    @Test
    void approvingTwice_changesNothing() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        approve(admin(), mentor, "STUDENT").andExpect(status().isOk());
        Map<String, Object> afterTheFirst = mentorRow(mentor);

        approve(admin(), mentor, "STUDENT").andExpect(status().isOk());

        assertEquals(afterTheFirst, mentorRow(mentor));
    }

    private Map<String, Object> mentorRow(Mentor mentor) {
        return jdbc.queryForMap("SELECT * FROM mentors WHERE mentor_id = ?", mentor.mentorId());
    }

    @Test
    void approvingAStandingThatHasSinceChanged_isRefused() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        doPut("/api/mentors/profile", mentor.session(), PROFESSOR).andExpect(status().isOk());

        approve(admin(), mentor, "STUDENT").andExpect(status().isConflict());

        assertOwnProfile(mentor, "approvalStatus", "WAITING");
    }

    @Test
    void refusing_tellsTheMentorWhy_andWaitsForThemToSendItAgain() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        Session admin = admin();

        refuse(admin, mentor, "Which college?").andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("REFUSED"));
        assertOwnProfile(mentor, "refusalReason", "Which college?");
        approve(admin, mentor, "STUDENT").andExpect(status().isConflict());

        Map<String, Object> sentAgain = new HashMap<>(PEER);
        sentAgain.put("refusalReasonSeen", "Which college?");
        doPut("/api/mentors/profile", mentor.session(), sentAgain).andExpect(status().isOk());
        approve(admin, mentor, "STUDENT").andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 501})
    void refusing_needsAReasonOfAtMost500Characters(int length) throws Exception {
        Mentor mentor = waitingMentor(PEER);

        refuse(admin(), mentor, "x".repeat(length)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reason").exists());
        assertOwnProfile(mentor, "approvalStatus", "WAITING");
    }

    @Test
    void refusing_acceptsTheLongestReason() throws Exception {
        refuse(admin(), waitingMentor(PEER), "x".repeat(500)).andExpect(status().isOk());
    }

    @Test
    void refusingAnApprovedMentor_isNotHowTheyAreRemoved() throws Exception {
        Mentor mentor = mentorWithProfile();

        refuse(admin(), mentor, "Changed my mind").andExpect(status().isConflict());

        assertOwnProfile(mentor, "approvalStatus", "APPROVED");
    }

    @Test
    void anAdmin_changesTheStandingOfAnApprovedMentorOnly() throws Exception {
        Session admin = admin();
        Mentor approved = mentorWithProfile();
        Mentor waiting = waitingMentor(PEER);

        changeStanding(admin, approved, "PROFESSOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.standing").value("PROFESSOR"));
        assertOwnProfile(approved, "approvalStatus", "APPROVED");
        doPut("/api/mentors/profile", approved.session(), PROFESSOR).andExpect(status().isOk());

        changeStanding(admin, waiting, "PROFESSOR").andExpect(status().isConflict());
    }

    @Test
    void changingAStanding_removesTheOldDetailsFromPublicViewAtOnce() throws Exception {
        String company = "x" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> profile = new HashMap<>(PROFESSIONAL);
        profile.put("company", company);
        Mentor mentor = waitingMentor(profile);
        Session admin = admin();
        approve(admin, mentor, "PROFESSIONAL").andExpect(status().isOk());

        changeStanding(admin, mentor, "PROFESSOR").andExpect(status().isOk());

        doGet("/api/mentors/" + mentor.mentorId() + "/profile", null)
                .andExpect(jsonPath("$.company").isEmpty())
                .andExpect(jsonPath("$.roleTitle").isEmpty());
        doGet("/api/mentors/search?keyword=" + company, null).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void anUnknownMentor_isNotFound() throws Exception {
        approve(admin(), new Mentor(null, 999_999), "STUDENT").andExpect(status().isNotFound());
    }

    private CompletableFuture<Integer> duringAnUncommitted(String change, Mentor mentor,
                                                           Callable<ResultActions> request) {
        return transaction.execute(otherRequest -> {
            jdbc.update("UPDATE mentors SET " + change + " WHERE mentor_id = ?", mentor.mentorId());
            CompletableFuture<Integer> running = CompletableFuture.supplyAsync(() -> {
                try {
                    return request.call().andReturn().getResponse().getStatus();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            waitUntilSomeoneIsBlocked();
            return running;
        });
    }

    @Test
    void aProfileSavedDuringAnApproval_doesNotUndoIt() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        Map<String, Object> edited = new HashMap<>(PEER);
        edited.put("bio", "Edited");

        CompletableFuture<Integer> save = duringAnUncommitted("approval_status = 'APPROVED'", mentor,
                () -> doPut("/api/mentors/profile", mentor.session(), edited));

        assertEquals(200, save.get(10, TimeUnit.SECONDS));
        assertOwnProfile(mentor, "approvalStatus", "APPROVED");
        assertOwnProfile(mentor, "bio", "Edited");
    }

    @Test
    void anApprovalDuringAStandingChange_isRefused() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        Session admin = admin();

        CompletableFuture<Integer> approval = duringAnUncommitted("standing = 'PROFESSOR'", mentor,
                () -> approve(admin, mentor, "STUDENT"));

        assertEquals(409, approval.get(10, TimeUnit.SECONDS));
        assertOwnProfile(mentor, "approvalStatus", "WAITING");
        assertOwnProfile(mentor, "standing", "PROFESSOR");
    }

    private void waitUntilSomeoneIsBlocked() {
        for (int attempt = 0; attempt < 100; attempt++) {
            Integer blocked = jdbc.queryForObject(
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
        throw new IllegalStateException("The save never waited for the approval");
    }
}
