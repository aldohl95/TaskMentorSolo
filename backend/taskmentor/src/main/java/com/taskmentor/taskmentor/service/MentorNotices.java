package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.CourseStatus;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.MentorCourseRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Component
class MentorNotices {

    private final MentorCourseRepository courseRepository;
    private final SlotRepository slotRepository;
    private final MentorEmails emails;
    private final EmailOutbox outbox;

    MentorNotices(MentorCourseRepository courseRepository, SlotRepository slotRepository, MentorEmails emails,
                  EmailOutbox outbox) {
        this.courseRepository = courseRepository;
        this.slotRepository = slotRepository;
        this.emails = emails;
        this.outbox = outbox;
    }

    void approved(MentorProfile mentor, Instant now) {
        outbox.add(emails.approved(recipient(mentor),
                courseRepository.findByMentor_MentorIdAndStatus(mentor.getMentorId(), CourseStatus.WAITING).stream()
                        .sorted(MentorCourse.BY_NAME).map(MentorCourse::getName).toList()), now);
    }

    void refused(MentorProfile mentor, Instant now) {
        outbox.add(emails.refused(recipient(mentor), mentor.getRefusalReason()), now);
    }

    void restored(MentorProfile mentor, Instant now) {
        outbox.add(emails.restored(recipient(mentor)), now);
    }

    void removed(MentorProfile mentor, CancelledSessions cancelled, Instant now) {
        outbox.add(emails.removed(recipient(mentor), mentor.getRefusalReason(),
                sessions(cancelled.sessions()), !cancelled.bookings().isEmpty()), now);
    }

    void courseApproved(MentorCourse course, Instant now) {
        MentorProfile mentor = course.getMentor();
        outbox.add(emails.courseApproved(recipient(mentor), course.getName()), now);
    }

    void courseRefused(MentorCourse course, Instant now) {
        MentorProfile mentor = course.getMentor();
        outbox.add(emails.courseRefused(recipient(mentor), course.getName(),
                course.getReason()), now);
    }

    void courseWithdrawn(MentorCourse course, CourseStatus before, List<Booking> cancelled, Instant now) {
        MentorProfile mentor = course.getMentor();
        List<Slot> paused = before == CourseStatus.DROPPED ? List.of()
                : slotRepository.findPausedListing(mentor.getMentorId(), course.getCourseId(), now);
        outbox.add(emails.courseWithdrawn(recipient(mentor), course.getName(),
                course.getReason(), sessions(cancelled.stream().map(Booking::getSlot).distinct().toList()),
                sessions(paused)), now);
    }

    private static MentorEmails.Recipient recipient(MentorProfile mentor) {
        return new MentorEmails.Recipient(mentor.getUser().getEmail(), mentor.getFirstName());
    }

    private static List<SessionLine> sessions(List<Slot> slots) {
        return slots.stream().sorted(Comparator.comparing(Slot::getStartsAt)).map(SessionLine::of).toList();
    }
}
