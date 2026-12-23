package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.StudentProfile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Component
public class BookingEmails {

    public record Person(String email, String firstName, String lastName) {

        public Person {
            firstName = EmailText.oneLine(firstName);
            lastName = EmailText.oneLine(lastName);
        }

        String fullName() {
            return firstName + " " + lastName;
        }
    }

    public record Details(Person student, Person mentor, SessionLine session, String topic, String meetingLink) {

        public Details {
            topic = EmailText.oneLine(topic);
        }

        static Details of(Booking booking, ContactDetails contact) {
            StudentProfile student = booking.getStudent();
            MentorProfile mentor = booking.getSlot().getMentor();
            return new Details(new Person(contact.studentEmail(), student.getFirstName(), student.getLastName()),
                    new Person(contact.mentorEmail(), mentor.getFirstName(), mentor.getLastName()),
                    SessionLine.of(booking.getSlot()), topicOf(booking), contact.meetingLink());
        }
    }

    public record DaySession(SessionLine session, boolean dropIn, List<Attendee> attendees) {
    }

    public record Attendee(String name, String topic) {

        public Attendee {
            name = EmailText.oneLine(name);
            topic = EmailText.oneLine(topic);
        }

        static Attendee of(Booking booking) {
            StudentProfile student = booking.getStudent();
            return new Attendee(student.getFirstName() + " " + student.getLastName(), topicOf(booking));
        }
    }

    static String topicOf(Booking booking) {
        return booking.getTask() == null ? null : booking.getTask().getTitle();
    }

    private final EmailText text;

    public BookingEmails(@Value("${app.url}") String appUrl, @Value("${campus.timezone}") ZoneId campusZone) {
        this.text = new EmailText(appUrl, campusZone);
    }

    public Email confirmation(Details booking, Instant cancelUntil, Instant now) {
        String subject = "You booked a session with " + booking.mentor().fullName();
        return toStudent(booking, subject, subject, cancelLine(booking, cancelUntil, now));
    }

    public Email dayBefore(Details booking, Instant cancelUntil, Instant now) {
        return reminder(booking, cancelLine(booking, cancelUntil, now));
    }

    public Email hourBefore(Details booking) {
        return reminder(booking);
    }

    public Email booked(Details booking, String message) {
        Person student = booking.student();
        List<String> lines = lines(booking);
        addLine(lines, student.firstName() + "'s email", student.email());
        addLine(lines, student.firstName() + "'s message", message);
        return toMentor(booking.mentor(), student.fullName() + " booked a session with you", lines);
    }

    public Email studentCancelled(Details booking, String reason) {
        List<String> lines = new ArrayList<>(List.of(text.session(booking.session())));
        addLine(lines, "Reason", reason);
        return toMentor(booking.mentor(), booking.student().fullName() + " cancelled their session with you", lines);
    }

    public Email mentorDay(Person mentor, List<DaySession> sessions) {
        List<String> lines = new ArrayList<>();
        sessions.forEach(session -> {
            lines.add(text.session(session.session()));
            if (session.dropIn()) {
                lines.add("  Drop-in");
            }
            session.attendees().forEach(attendee -> lines.add("  " + attendee.name()
                    + (attendee.topic() == null ? "" : ": " + attendee.topic())));
        });
        return toMentor(mentor, "Your sessions on " + text.day(sessions.get(0).session().startsAt()), lines);
    }

    private Email reminder(Details booking, String... after) {
        String mentor = booking.mentor().fullName();
        return toStudent(booking, "Reminder: your session with " + mentor + ", " + text.when(booking.session().startsAt()),
                "Your session with " + mentor + " is coming up", after);
    }

    private Email toStudent(Details booking, String subject, String intro, String... after) {
        List<String> lines = lines(booking);
        addLine(lines, "Meeting link", booking.meetingLink());
        addLine(lines, booking.mentor().firstName() + "'s email", booking.mentor().email());
        return email(booking.student(), subject, intro, lines, after);
    }

    private Email toMentor(Person mentor, String subject, List<String> lines) {
        return email(mentor, subject, subject, lines, text.openTaskMentor());
    }

    private Email email(Person to, String subject, String intro, List<String> lines, String... after) {
        List<String> paragraphs = new ArrayList<>(List.of(intro + ":", "  " + String.join("\n  ", lines)));
        paragraphs.addAll(List.of(after));
        return EmailText.email(to.email(), to.firstName(), subject, paragraphs);
    }

    private String cancelLine(Details booking, Instant cancelUntil, Instant now) {
        return now.isBefore(cancelUntil)
                ? "You can cancel until " + text.when(cancelUntil) + ": " + text.dashboard()
                : "It's too late to cancel in TaskMentor. If you can't come, email " + booking.mentor().firstName() + ".";
    }

    private List<String> lines(Details booking) {
        List<String> lines = new ArrayList<>(List.of(text.session(booking.session())));
        addLine(lines, "Topic", booking.topic());
        return lines;
    }

    private static void addLine(List<String> lines, String label, String value) {
        if (value != null && !value.isBlank()) {
            lines.add(label + ": " + value.strip().replaceAll("\\R", "\n    "));
        }
    }
}
