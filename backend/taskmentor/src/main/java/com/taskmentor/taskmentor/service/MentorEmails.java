package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Component
public class MentorEmails {

    public record Recipient(String to, String firstName) {
    }

    private final EmailText text;

    public MentorEmails(@Value("${app.url}") String appUrl, @Value("${campus.timezone}") ZoneId campusZone) {
        this.text = new EmailText(appUrl, campusZone);
    }

    public Email approved(Recipient recipient, List<String> waitingCourses) {
        String subject = "Your TaskMentor mentor profile is approved";
        List<String> paragraphs = new ArrayList<>(List.of(subject + ".", "You can now add sessions."));
        if (!waitingCourses.isEmpty()) {
            paragraphs.add("Still waiting for review: " + String.join(", ", waitingCourses)
                    + ". You'll get an email for each.");
        }
        return email(recipient, subject, paragraphs);
    }

    public Email refused(Recipient recipient, String reason) {
        String subject = "Your TaskMentor mentor profile wasn't approved";
        return email(recipient, subject, List.of(subject + ".", "Reason: " + reason,
                "You can change your profile and send it again from My Profile."));
    }

    public Email restored(Recipient recipient) {
        String subject = "You're a TaskMentor mentor again";
        return email(recipient, subject, List.of(subject + ".",
                "Your earlier sessions stay cancelled. You can add new ones."));
    }

    public Email removed(Recipient recipient, String reason, List<SessionLine> cancelled, boolean anyBooked) {
        String subject = "You've been removed as a TaskMentor mentor";
        List<String> paragraphs = new ArrayList<>(List.of(subject + ".", "Reason: " + reason));
        if (!cancelled.isEmpty()) {
            paragraphs.add("These upcoming sessions were cancelled:\n\n" + list(cancelled));
        }
        if (anyBooked) {
            paragraphs.add("Students who had booked them were told.");
        }
        return email(recipient, subject, paragraphs);
    }

    public Email courseApproved(Recipient recipient, String course) {
        String subject = course + " is approved";
        return email(recipient, subject, List.of(subject + ".",
                "Students can now book " + course + ", including in any of your sessions that list it."));
    }

    public Email courseRefused(Recipient recipient, String course, String reason) {
        String subject = course + " wasn't approved";
        return email(recipient, subject, List.of(subject + ".", "Reason: " + reason,
                "You can ask again from the Courses tab."));
    }

    public Email courseWithdrawn(Recipient recipient, String course, String reason, List<SessionLine> cancelled,
                                 List<SessionLine> paused) {
        String subject = "Approval for " + course + " was taken back";
        List<String> paragraphs = new ArrayList<>(List.of(subject + ".", "Reason: " + reason));
        if (!cancelled.isEmpty()) {
            paragraphs.add("Bookings for " + course + " were cancelled in these sessions, and the students were told:\n\n"
                    + list(cancelled));
        }
        if (!paused.isEmpty()) {
            paragraphs.add("These sessions now list no approved course, so students can't book them. "
                    + "Change their courses or ask for " + course + " again:\n\n" + list(paused));
        }
        return email(recipient, subject, paragraphs);
    }

    private String list(List<SessionLine> sessions) {
        return String.join("\n", sessions.stream().map(session -> "  " + text.session(session))
                .toList());
    }

    private Email email(Recipient recipient, String subject, List<String> paragraphs) {
        StringBuilder body = new StringBuilder().append("Hi ").append(recipient.firstName()).append(",\n\n");
        paragraphs.forEach(paragraph -> body.append(paragraph).append("\n\n"));
        body.append("Open TaskMentor: ").append(text.dashboard()).append("\n\n").append(EmailText.SIGN_OFF);
        return new Email(recipient.to(), subject, body.toString());
    }
}
