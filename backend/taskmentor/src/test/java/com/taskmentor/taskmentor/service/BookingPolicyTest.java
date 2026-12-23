package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.StudentProfile;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
