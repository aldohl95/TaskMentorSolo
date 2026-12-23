package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.enums.MeetingMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

@Component
public class NoticeEmails {

    public enum Cause { MENTOR_CANCELLED, MOVED, MENTOR_REMOVED, COURSE_WITHDRAWN, COURSE_DROPPED, COURSES_CHANGED }

    public record Session(Instant startsAt, Instant endsAt, MeetingMode mode, String building, String room,
                          Instant wasStartsAt, Instant wasEndsAt, ContactDetails contact) {
    }

    public record Notice(Cause cause, String to, String studentFirstName, String mentorFirstName, String mentorLastName,
                         String course, String reason, boolean canBookAgain, List<Session> sessions) {
    }

    private final EmailText text;

    public NoticeEmails(@Value("${app.url}") String appUrl, @Value("${campus.timezone}") ZoneId campusZone) {
        this.text = new EmailText(appUrl, campusZone);
    }

    public Email write(Notice notice) {
        String mentor = notice.mentorFirstName() + " " + notice.mentorLastName();
        String subject = switch (notice.cause()) {
            case MENTOR_CANCELLED -> mentor + " cancelled " + byCount(notice, "your session", "{count} of your sessions");
            case MOVED -> mentor + " moved " + byCount(notice, "your session", "{count} of your sessions");
            case MENTOR_REMOVED, COURSE_WITHDRAWN -> byCount(notice, "Your session with ", "Your {count} sessions with ")
                    + mentor + byCount(notice, " is cancelled", " are cancelled");
            case COURSE_DROPPED -> mentor + " stopped tutoring " + notice.course();
            case COURSES_CHANGED -> mentor + " changed what "
                    + byCount(notice, "your session covers", "{count} of your sessions cover");
        };
        String intro = switch (notice.cause()) {
            case COURSE_DROPPED -> subject + ", so "
                    + byCount(notice, "your session is cancelled", "{count} of your sessions are cancelled");
            case COURSES_CHANGED -> subject + ", so "
                    + byCount(notice, "your booking is cancelled", "{count} of your bookings are cancelled");
            default -> subject;
        };
        StringBuilder body = new StringBuilder()
                .append("Hi ").append(notice.studentFirstName()).append(",\n\n")
                .append(intro).append(":\n\n");
        if (notice.cause() == Cause.MOVED) {
            notice.sessions().forEach(session -> body.append(movedSession(notice, session)).append("\n"));
            body.append("You can cancel for free any time before a moved session starts: ").append(text.bookings()).append("\n\n");
        } else {
            notice.sessions().forEach(session -> body.append("  ").append(describe(session)).append("\n"));
            body.append("\n");
            body.append(switch (notice.cause()) {
                case MENTOR_REMOVED -> mentor + " is no longer available on TaskMentor.";
                case COURSE_WITHDRAWN -> notice.course() + " is no longer offered with " + mentor + ".";
                default -> notice.mentorFirstName() + "'s reason: " + notice.reason();
            }).append("\n\n");
            body.append(notice.canBookAgain()
                    ? "You can book another time with " + notice.mentorFirstName() + " in TaskMentor: " + text.bookings()
                    : "You can find another mentor in TaskMentor: " + text.findTutor()).append("\n\n");
        }
        body.append(EmailText.SIGN_OFF);
        return new Email(notice.to(), subject, body.toString());
    }

    private static String byCount(Notice notice, String one, String several) {
        int count = notice.sessions().size();
        return count == 1 ? one : several.replace("{count}", String.valueOf(count));
    }

    private String movedSession(Notice notice, Session session) {
        StringBuilder lines = new StringBuilder()
                .append("  Was: ").append(text.when(session.wasStartsAt(), session.wasEndsAt())).append("\n")
                .append("  Now: ").append(describe(session)).append("\n");
        ContactDetails contact = session.contact();
        if (contact.meetingLink() != null) {
            lines.append("  Meeting link: ").append(contact.meetingLink()).append("\n");
        }
        if (contact.mentorEmail() != null) {
            lines.append("  ").append(notice.mentorFirstName()).append("'s email: ").append(contact.mentorEmail()).append("\n");
        }
        return lines.toString();
    }

    private String describe(Session session) {
        return text.session(new SessionLine(session.startsAt(), session.endsAt(), session.mode(), session.building(),
                session.room()));
    }
}
