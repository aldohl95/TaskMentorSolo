package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookingPolicyTest {

    private static final Instant NOON = Instant.parse("2027-03-01T12:00:00Z");
    private static final BookingPolicy POLICY = new BookingPolicy(8, Duration.ofHours(2), Duration.ofHours(1),
            Duration.ofHours(1));

    private static Booking onlineAtNoon(Instant bookedAt, Instant movedAt) {
        AvailabilityRule rule = new AvailabilityRule(new MentorProfile(), new AvailabilityRuleRequest(DayOfWeek.MONDAY,
                LocalTime.of(12, 0), LocalTime.of(12, 30), LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 1), 30, 1,
                MeetingMode.ONLINE, null, null, "https://meet.example.com/x", null, false), bookedAt);
        Slot slot = new Slot(rule, NOON, NOON.plus(Duration.ofMinutes(30)));
        ReflectionTestUtils.setField(slot, "movedAt", movedAt);
        return new Booking(new StudentProfile(), slot, null, null, bookedAt);
    }

    @Test
    void withoutAMove_anOnlineBookingCanBeCancelledUntilAnHourBefore() {
        Booking booking = onlineAtNoon(Instant.parse("2027-03-01T09:00:00Z"), null);

        assertTrue(POLICY.canCancel(booking, Instant.parse("2027-03-01T10:59:59Z")));
        assertFalse(POLICY.canCancel(booking, Instant.parse("2027-03-01T11:00:00Z")));
        assertEquals(Instant.parse("2027-03-01T11:00:00Z"), POLICY.cancelUntil(booking));
    }

    @Test
    void aStudentWhoBookedBeforeTheLatestMove_canCancelUntilTheStart() {
        Booking booking = onlineAtNoon(Instant.parse("2027-03-01T09:00:00Z"), Instant.parse("2027-03-01T10:00:00Z"));

        assertTrue(POLICY.canCancel(booking, Instant.parse("2027-03-01T11:59:59Z")));
        assertFalse(POLICY.canCancel(booking, NOON));
        assertEquals(NOON, POLICY.cancelUntil(booking));
    }

    @Test
    void aStudentWhoBookedAfterTheMove_followsTheNormalNotice() {
        Booking booking = onlineAtNoon(Instant.parse("2027-03-01T10:30:00Z"), Instant.parse("2027-03-01T10:00:00Z"));

        assertFalse(POLICY.canCancel(booking, Instant.parse("2027-03-01T11:00:00Z")));
        assertEquals(Instant.parse("2027-03-01T11:00:00Z"), POLICY.cancelUntil(booking));
    }

    private static Booking withEmails(Booking booking) {
        booking.getStudent().setUser(user("maya@college.edu"));
        MentorProfile mentor = new MentorProfile();
        mentor.setUser(user("ana@college.edu"));
        ReflectionTestUtils.setField(booking.getSlot(), "mentor", mentor);
        return booking;
    }

    private static User user(String email) {
        User user = new User();
        user.setEmail(email);
        return user;
    }

    @Test
    void contactDetails_areAllShownWhileTheBookingIsBookedAndTheSessionHasNotEnded() {
        Booking booking = withEmails(onlineAtNoon(Instant.parse("2027-03-01T09:00:00Z"), null));

        ContactDetails shown = POLICY.contactDetails(booking, Instant.parse("2027-03-01T12:29:59Z"));

        assertEquals(new ContactDetails("https://meet.example.com/x", "ana@college.edu", "maya@college.edu"), shown);
    }

    @Test
    void contactDetails_areAllHiddenOnceTheSessionEnds() {
        Booking booking = withEmails(onlineAtNoon(Instant.parse("2027-03-01T09:00:00Z"), null));

        ContactDetails hidden = POLICY.contactDetails(booking, Instant.parse("2027-03-01T12:30:00Z"));

        assertNull(hidden.meetingLink());
        assertNull(hidden.mentorEmail());
        assertNull(hidden.studentEmail());
    }

    @Test
    void contactDetails_areAllHiddenOnACancelledBooking() {
        Booking booking = withEmails(onlineAtNoon(Instant.parse("2027-03-01T09:00:00Z"), null));
        ReflectionTestUtils.setField(booking, "status", BookingStatus.CANCELLED);

        assertEquals(ContactDetails.HIDDEN, POLICY.contactDetails(booking, Instant.parse("2027-03-01T10:00:00Z")));
    }
}
