package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HoursReportApiTest extends HoursTest {

    private static final LocalDate TODAY = LocalDate.now(CAMPUS);

    private ResultActions report(Session as, LocalDate from, LocalDate to) throws Exception {
        return doGet("/api/reports/hours?from=" + from + "&to=" + to, as);
    }

    private String collegeIdOf(Session student) throws Exception {
        return body(doGet("/api/students/profile", student)).get("collegeId").asText();
    }

    @Test
    void aTutorSeesOneRowPerStudentAtTheirLoggedSessions() throws Exception {
        Session ana = studentWithProfile();
        long slotId = logged(maya, math151Task, 25, ana);

        JsonNode rows = body(report(maya.session(), TODAY.minusDays(7), TODAY).andExpect(status().isOk())).get("rows");

        assertEquals(1, rows.size());
        JsonNode row = rows.get(0);
        assertEquals(slotId, row.get("slotId").asLong());
        assertEquals("STUDENT", row.get("kind").asText());
        assertEquals("Sam Student", row.get("studentName").asText());
        assertEquals(collegeIdOf(ana), row.get("collegeId").asText());
        assertEquals(25, row.get("minutes").asInt());
        assertEquals("WAITING", row.get("status").asText());
        assertFalse(row.get("counted").asBoolean());
        assertTrue(row.get("course").asText().endsWith(" 151"));
    }

    private void confirm(Session student) throws Exception {
        for (JsonNode row : body(doGet("/api/attendance/mine", student))) {
            if (row.get("status").asText().equals("WAITING")) {
                doPost("/api/attendance/" + row.get("attendanceId").asLong() + "/confirm", student, Map.of())
                        .andExpect(status().isOk());
            }
        }
    }

    private void dispute(Session student) throws Exception {
        long id = body(doGet("/api/attendance/mine", student)).get(0).get("attendanceId").asLong();
        doPost("/api/attendance/" + id + "/dispute", student, Map.of()).andExpect(status().isOk());
    }

    @Test
    void onlyTheTutorsOwnLoggedSessionsInTheRange_appear() throws Exception {
        long inRange = logged(maya, math151Task, 30, studentWithProfile());
        long tooOld = logged(maya, math151Task, 30, studentWithProfile());
        endedAgo(tooOld, Duration.ofDays(10));
        long unlogged = bookedSession(maya, math151Task, studentWithProfile());
        endedRecently(unlogged);
        Mentor sam = mentorWithProfile();
        logged(sam, tutoringTask(approvedCourse(admin, sam, createSubject(admin, uniqueSubject()), "151")), 30,
                studentWithProfile());

        JsonNode rows = body(report(maya.session(), TODAY.minusDays(5), TODAY)).get("rows");

        assertEquals(List.of(inRange), rows.findValues("slotId").stream().map(JsonNode::asLong).toList());
        report(maya.session(), TODAY, TODAY.minusDays(1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The start date must not be after the end date"));
        report(studentWithProfile(), TODAY.minusDays(5), TODAY).andExpect(status().isForbidden());
        doGet("/api/reports/hours?from=yesterday&to=" + TODAY, maya.session()).andExpect(status().isBadRequest());
    }

    @Test
    void studentMinutesCountEachConfirmedRow_andTutorMinutesCountEachSessionOnce() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        Session kai = studentWithProfile();
        Session zoe = studentWithProfile();
        Session ivy = studentWithProfile();
        logged(maya, math151Task, 30, ana, leo);
        logged(maya, math151Task, 20, kai, ivy);
        logged(maya, math151Task, 25, zoe);
        confirm(ana);
        confirm(leo);
        confirm(kai);
        dispute(zoe);

        JsonNode report = body(report(maya.session(), TODAY.minusDays(7), TODAY));

        assertEquals(30 + 30 + 20, report.get("studentMinutes").asInt());
        assertEquals(30 + 20, report.get("tutorMinutes").asInt());
        assertEquals(List.of(true, true, true, false, false), report.get("rows").findValues("counted").stream()
                .map(JsonNode::asBoolean).sorted(Comparator.reverseOrder()).toList());
    }

    @Test
    void aDropInAddsARowPerCheckIn_andAnUnverifiedWalkInsLineThatNeverCounts() throws Exception {
        Session ana = studentWithProfile();
        long dropIn = dropInWithCheckIns(ana);
        logDropIn(dropIn, 30, 4).andExpect(status().isCreated());

        JsonNode report = body(report(maya.session(), TODAY.minusDays(7), TODAY));
        JsonNode rows = report.get("rows");

        assertEquals(List.of("STUDENT", "WALK_INS"), rows.findValuesAsText("kind"));
        assertEquals("CONFIRMED", rows.get(0).get("status").asText());
        assertTrue(rows.get(0).get("course").asText().endsWith(" 151"));
        assertEquals(4, rows.get(1).get("walkIns").asInt());
        assertEquals("UNVERIFIED", rows.get(1).get("status").asText());
        assertFalse(rows.get(1).get("counted").asBoolean());
        assertEquals(30, report.get("studentMinutes").asInt());
        assertEquals(30, report.get("tutorMinutes").asInt());
    }

    @Test
    void aSessionNobodyCameTo_isOneLine_andCountsTutorMinutesOnlyOnceAnAdminConfirmsIt() throws Exception {
        long slotId = bookedSession(maya, math151Task, studentWithProfile());
        endedRecently(slotId);
        long hourLogId = body(logHours(maya, slotId, 30, List.of()).andExpect(status().isCreated())).get("hourLogId").asLong();

        JsonNode waiting = body(report(maya.session(), TODAY.minusDays(7), TODAY));
        assertEquals(List.of("NOBODY_CAME"), waiting.get("rows").findValuesAsText("kind"));
        assertEquals("WAITING", waiting.get("rows").get(0).get("status").asText());
        assertEquals(0, waiting.get("tutorMinutes").asInt());

        doPost("/api/admin/hours/" + hourLogId + "/confirm", admin, Map.of()).andExpect(status().isOk());

        JsonNode confirmed = body(report(maya.session(), TODAY.minusDays(7), TODAY));
        assertEquals("ADMIN_CONFIRMED", confirmed.get("rows").get(0).get("status").asText());
        assertEquals(30, confirmed.get("tutorMinutes").asInt());
        assertEquals(0, confirmed.get("studentMinutes").asInt());
    }

    @Test
    void aStudentWhoseCollegeIdIsGone_showsNoId() throws Exception {
        Session ana = studentWithProfile();
        logged(maya, math151Task, 30, ana);
        jdbc.update("UPDATE students SET college_id = NULL WHERE user_id = ?", ana.userId());

        JsonNode row = body(report(maya.session(), TODAY.minusDays(7), TODAY)).get("rows").get(0);

        assertTrue(row.get("collegeId").isNull());
    }

    @Test
    void anAdminSeesEveryTutorsRows_withTheirNames_andCanFilterByTutor() throws Exception {
        Mentor sam = mentorWithProfile();
        long mayas = logged(maya, math151Task, 30, studentWithProfile());
        long sams = logged(sam, tutoringTask(approvedCourse(admin, sam, createSubject(admin, uniqueSubject()), "151")), 30,
                studentWithProfile());
        String range = "?from=" + TODAY.minusDays(7) + "&to=" + TODAY;

        List<Long> all = body(doGet("/api/admin/reports/hours" + range, admin).andExpect(status().isOk()))
                .get("rows").findValues("slotId").stream().map(JsonNode::asLong).toList();
        JsonNode onlySam = body(doGet("/api/admin/reports/hours" + range + "&mentorId=" + sam.mentorId(), admin)).get("rows");

        assertTrue(all.containsAll(List.of(mayas, sams)));
        assertEquals(List.of(sams), onlySam.findValues("slotId").stream().map(JsonNode::asLong).toList());
        assertEquals("Mia Mentor", onlySam.get(0).get("tutorName").asText());
        doGet("/api/admin/reports/hours" + range, maya.session()).andExpect(status().isForbidden());
    }

    @Test
    void theCsv_hasTheSameRowsAndBothTotals_andNoTutorColumnForTheTutor() throws Exception {
        Session ana = studentWithProfile();
        doPut("/api/students/profile", ana, Map.of("firstName", "Ana", "lastName", "Lopez", "collegeId", collegeIdOf(ana)))
                .andExpect(status().isOk());
        logged(maya, math151Task, 25, ana);
        confirm(ana);
        long dropIn = dropInWithCheckIns();
        logDropIn(dropIn, 30, 4).andExpect(status().isCreated());

        var response = doGet("/api/reports/hours.csv?from=" + TODAY.minusDays(7) + "&to=" + TODAY, maya.session())
                .andExpect(status().isOk()).andReturn().getResponse();
        List<String> lines = csvLines(response.getContentAsString(StandardCharsets.UTF_8));

        assertTrue(response.getContentType().startsWith("text/csv"));
        assertEquals("attachment; filename=\"hours-" + TODAY.minusDays(7) + "-to-" + TODAY + ".csv\"",
                response.getHeader("Content-Disposition"));
        assertEquals("\"Date\",\"Start\",\"End\",\"Course\",\"Student\",\"College ID\",\"Minutes\",\"Status\",\"Counted\"",
                lines.get(0));
        String anasId = collegeIdOf(ana);
        assertTrue(lines.stream().anyMatch(line -> line.contains("\"Ana Lopez\",\"" + anasId
                + "\",\"25\",\"Confirmed\",\"Yes\"")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("\"No check-ins\",\"\",\"30\",\"Waiting\",\"No\"")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("\"Unverified walk-ins: 4\",\"\",\"30\",\"Unverified\",\"No\"")));
        assertEquals(List.of("\"Total student-minutes\",\"25\"", "\"Total tutor-minutes\",\"25\""),
                lines.subList(lines.size() - 2, lines.size()));
    }

    @Test
    void theCsv_neutralisesFormulas_quotesQuotes_andShowsNoId() throws Exception {
        Session ana = studentWithProfile();
        doPut("/api/students/profile", ana, Map.of("firstName", "=HYPERLINK(\"http://x\")", "lastName", "@Lopez",
                "collegeId", collegeIdOf(ana))).andExpect(status().isOk());
        logged(maya, math151Task, 25, ana);
        jdbc.update("UPDATE students SET college_id = NULL WHERE user_id = ?", ana.userId());

        String csv = doGet("/api/admin/reports/hours.csv?from=" + TODAY.minusDays(7) + "&to=" + TODAY + "&mentorId="
                + maya.mentorId(), admin).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        List<String> lines = csvLines(csv);

        assertTrue(lines.get(0).contains("\"Tutor\""));
        assertTrue(lines.get(1).contains("\"'=HYPERLINK(\"\"http://x\"\") @Lopez\",\"No ID\""), lines.get(1));
    }

    @Test
    void theCsv_neutralisesEveryRiskyFirstCharacter() throws Exception {
        List<String> risky = List.of("+1", "-1", "\tTab", "\rReturn");
        for (String name : risky) {
            Session student = studentWithProfile();
            doPut("/api/students/profile", student, Map.of("firstName", name, "lastName", "X",
                    "collegeId", collegeIdOf(student))).andExpect(status().isOk());
            logged(maya, math151Task, 25, student);
        }

        String csv = doGet("/api/reports/hours.csv?from=" + TODAY.minusDays(7) + "&to=" + TODAY, maya.session())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        for (String name : risky) {
            assertTrue(csv.contains("\"'" + name + " X\""), name);
        }
    }

    private static List<String> csvLines(String csv) {
        return List.of(csv.replace("\uFEFF", "").split("\r\n"));
    }

    @Test
    void withoutDates_theReportCoversThisMonthSoFarOnCampus_andSaysWhichDates() throws Exception {
        JsonNode report = body(doGet("/api/reports/hours", maya.session()).andExpect(status().isOk()));

        assertEquals(TODAY.withDayOfMonth(1).toString(), report.get("from").asText());
        assertEquals(TODAY.toString(), report.get("to").asText());
    }

    @Test
    void aRangeOfAYearOrMore_isRefused() throws Exception {
        report(maya.session(), TODAY.minusDays(365), TODAY).andExpect(status().isOk());
        report(maya.session(), TODAY.minusDays(366), TODAY).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Choose dates less than a year apart"));
        doGet("/api/admin/reports/hours?from=1900-01-01&to=2999-12-31", admin).andExpect(status().isBadRequest());
    }

    @Test
    void theRange_followsCampusMidnightAtBothEnds() throws Exception {
        LocalDate from = TODAY.minusDays(20);
        LocalDate to = TODAY.minusDays(10);
        List<Long> sessions = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            sessions.add(logged(maya, math151Task, 1, studentWithProfile()));
        }
        startAt(sessions.get(0), from.atStartOfDay(CAMPUS).minusMinutes(1).toInstant());
        startAt(sessions.get(1), from.atStartOfDay(CAMPUS).plusMinutes(1).toInstant());
        startAt(sessions.get(2), to.plusDays(1).atStartOfDay(CAMPUS).minusMinutes(2).toInstant());
        startAt(sessions.get(3), to.plusDays(1).atStartOfDay(CAMPUS).toInstant());

        JsonNode rows = body(report(maya.session(), from, to)).get("rows");

        assertEquals(List.of(sessions.get(1), sessions.get(2)), rows.findValues("slotId").stream().map(JsonNode::asLong).toList());
    }

    private void startAt(long slotId, Instant start) {
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?", Timestamp.from(start),
                Timestamp.from(start.plusSeconds(60)), slotId);
    }

    @Test
    void anEmptyBookedSessionShowsItsCourse_anEmptyDropInSaysNoCheckIns_andAConfirmedOneCounts() throws Exception {
        long booked = bookedSession(maya, math151Task, studentWithProfile());
        endedRecently(booked);
        logHours(maya, booked, 30, List.of()).andExpect(status().isCreated());
        long dropIn = dropInWithCheckIns();
        long dropInLog = body(logDropIn(dropIn, 20, 3)).get("hourLogId").asLong();
        endedAgo(dropIn, Duration.ofHours(30));
        doPost("/api/admin/hours/" + dropInLog + "/confirm", admin, Map.of()).andExpect(status().isOk());

        JsonNode rows = body(report(maya.session(), TODAY.minusDays(7), TODAY)).get("rows");
        JsonNode empty = rows.findParents("kind").stream().filter(row -> row.get("kind").asText().equals("NOBODY_CAME"))
                .findFirst().orElseThrow();
        JsonNode noCheckIns = rows.findParents("kind").stream()
                .filter(row -> row.get("kind").asText().equals("NO_CHECK_INS")).findFirst().orElseThrow();

        assertTrue(empty.get("course").asText().endsWith(" 151"));
        assertFalse(empty.get("counted").asBoolean());
        assertEquals("ADMIN_CONFIRMED", noCheckIns.get("status").asText());
        assertTrue(noCheckIns.get("counted").asBoolean());
    }

    @Test
    void aRejectedRow_countsTowardNeitherTotal() throws Exception {
        Session ana = studentWithProfile();
        logged(maya, math151Task, 30, ana);
        long anas = body(doGet("/api/attendance/mine", ana)).get(0).get("attendanceId").asLong();
        doPost("/api/attendance/" + anas + "/dispute", ana, Map.of()).andExpect(status().isOk());
        doPost("/api/admin/attendance/" + anas + "/reject", admin, Map.of("reason", "Not there")).andExpect(status().isOk());

        JsonNode report = body(report(maya.session(), TODAY.minusDays(7), TODAY));

        assertEquals("REJECTED", report.get("rows").get(0).get("status").asText());
        assertEquals(0, report.get("studentMinutes").asInt());
        assertEquals(0, report.get("tutorMinutes").asInt());
    }

    @Test
    void aTutorsCsvHoldsOnlyTheirRows_andTheAdminCsvIsForAdminsOnly() throws Exception {
        Mentor sam = mentorWithProfile();
        doPut("/api/mentors/profile", sam.session(), Map.of("firstName", "=Sam", "lastName", "Tutor",
                "standing", "PROFESSIONAL", "roleTitle", "Engineer", "company", "Acme")).andExpect(status().isOk());
        long samsCourse = approvedCourse(admin, sam, createSubject(admin, "@Calc " + UUID.randomUUID()), "151");
        logged(sam, tutoringTask(samsCourse), 30, studentWithProfile());
        logged(maya, math151Task, 25, studentWithProfile());
        String range = "?from=" + TODAY.minusDays(7) + "&to=" + TODAY;

        String mayas = doGet("/api/reports/hours.csv" + range, maya.session()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        String all = doGet("/api/admin/reports/hours.csv" + range + "&mentorId=" + sam.mentorId(), admin).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertFalse(mayas.contains("Calc"));
        assertTrue(all.contains("\"'=Sam Tutor\""));
        assertTrue(all.contains("\"'@Calc "));
        doGet("/api/admin/reports/hours.csv" + range, maya.session()).andExpect(status().isForbidden());
    }
}
