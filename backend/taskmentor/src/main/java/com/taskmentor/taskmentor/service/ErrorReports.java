package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.ErrorReportRequest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.enums.ErrorReportKind;
import jakarta.persistence.EntityManager;
import org.hibernate.query.TypedParameterValue;
import org.hibernate.type.StandardBasicTypes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

@Service
public class ErrorReports {

    private static final Logger log = LoggerFactory.getLogger(ErrorReports.class);

    private static final long NEW_PROBLEM_LOCK = 5_019_001L;

    private static final int MAX_NEW_A_DAY = 50;
    private static final int MAX_EMAILS_A_DAY = 10;
    private static final Duration KEEP = Duration.ofDays(30);

    private final EntityManager entityManager;
    private final EmailOutbox outbox;
    private final String owner;
    private final EmailText text;

    public ErrorReports(EntityManager entityManager, EmailOutbox outbox, @Value("${error-reports.email}") String owner,
                        @Value("${app.url}") String appUrl, @Value("${campus.timezone}") ZoneId campusZone) {
        this.entityManager = entityManager;
        this.outbox = outbox;
        this.owner = owner.trim();
        this.text = new EmailText(appUrl, campusZone);
        if (this.owner.isEmpty()) {
            log.warn("ERROR_REPORTS_EMAIL is not set: frontend errors are saved, but nobody is emailed about them");
        }
    }

    @Transactional
    public void record(ErrorReportRequest report, Instant now) {
        String fingerprint = fingerprint(report);
        if (countAgain(fingerprint, now)) {
            return;
        }
        waitForOtherNewProblems();
        if (countAgain(fingerprint, now)) {
            return;
        }
        int newToday = newSince(now.minus(Duration.ofDays(1)));
        if (newToday >= MAX_NEW_A_DAY) {
            return;
        }
        insert(fingerprint, report, now);
        if (newToday + 1 == MAX_NEW_A_DAY) {
            log.warn("{} new frontend problems in 24 hours: more new ones are dropped until there is room", MAX_NEW_A_DAY);
        }
        if (newToday < MAX_EMAILS_A_DAY && !owner.isEmpty()) {
            outbox.add(email(report, now, newToday + 1 == MAX_EMAILS_A_DAY), now);
        }
    }

    @Transactional
    void deleteOld(Instant now) {
        entityManager.createNativeQuery("DELETE FROM error_reports WHERE last_seen_at <= :cutoff")
                .setParameter("cutoff", now.minus(KEEP))
                .executeUpdate();
    }

    private int newSince(Instant start) {
        return ((Number) entityManager.createNativeQuery("SELECT count(*) FROM error_reports WHERE first_seen_at > :start")
                .setParameter("start", start)
                .getSingleResult()).intValue();
    }

    private void waitForOtherNewProblems() {
        entityManager.createNativeQuery("SELECT 1 FROM pg_advisory_xact_lock(:lock)")
                .setParameter("lock", NEW_PROBLEM_LOCK)
                .getSingleResult();
    }

    private boolean countAgain(String fingerprint, Instant now) {
        return entityManager.createNativeQuery("UPDATE error_reports SET times_seen = times_seen + 1, "
                        + "last_seen_at = :now WHERE fingerprint = :fingerprint")
                .setParameter("now", now)
                .setParameter("fingerprint", fingerprint)
                .executeUpdate() == 1;
    }

    private void insert(String fingerprint, ErrorReportRequest report, Instant now) {
        entityManager.createNativeQuery("INSERT INTO error_reports (fingerprint, kind, error_type, place, status, fields, "
                        + "positions, version, browser, role, times_seen, first_seen_at, last_seen_at) VALUES (:fingerprint, "
                        + ":kind, :errorType, :place, :status, :fields, :positions, :version, :browser, :role, 1, :now, :now)")
                .setParameter("fingerprint", fingerprint)
                .setParameter("kind", report.kind().name())
                .setParameter("errorType", report.errorType())
                .setParameter("place", report.place())
                .setParameter("status", new TypedParameterValue<>(StandardBasicTypes.INTEGER, report.status()))
                .setParameter("fields", String.join(" ", report.fields()))
                .setParameter("positions", String.join(" ", report.positions()))
                .setParameter("version", report.version())
                .setParameter("browser", report.browser())
                .setParameter("role", report.role())
                .setParameter("now", now)
                .executeUpdate();
    }

    private Email email(ErrorReportRequest report, Instant now, boolean lastToday) {
        List<String> details = new ArrayList<>(List.of(
                "Where: " + report.place(),
                "Error: " + report.errorType()));
        if (report.status() != null) {
            details.add("Status: " + report.status());
        }
        if (!report.fields().isEmpty()) {
            details.add("Wrong fields: " + String.join(", ", report.fields()));
        }
        details.add("When: " + text.when(now));
        details.add("Who: " + report.role() + ", " + report.browser());
        details.add("Version: " + report.version());

        List<String> paragraphs = new ArrayList<>(List.of(whatHappened(report.kind()), String.join("\n", details)));
        if (report.kind() == ErrorReportKind.SERVER_ERROR) {
            paragraphs.add("The full error is in the server log at that time.");
        }
        if (!report.positions().isEmpty()) {
            paragraphs.add("To see the lines of code, check out that version and run this in frontend:\nnpm run trace -- "
                    + String.join(" ", report.positions()));
        }
        paragraphs.add("This problem is emailed once. Its count is in the error_reports table.");
        if (lastToday) {
            paragraphs.add("This is the last email for now: " + MAX_EMAILS_A_DAY + " new problems in 24 hours. Later ones are "
                    + "only in the error_reports table, which takes " + MAX_NEW_A_DAY + " in 24 hours.");
        }
        return new Email(owner, "TaskMentor problem: " + report.errorType() + " at " + report.place(),
                EmailText.paragraphs(paragraphs) + EmailText.SIGN_OFF);
    }

    private static String whatHappened(ErrorReportKind kind) {
        return switch (kind) {
            case CRASH -> "A page crashed.";
            case UNCAUGHT -> "An error on a page wasn't handled.";
            case WRONG_REPLY -> "The server's reply wasn't what the page expected.";
            case SERVER_ERROR -> "The server failed to answer a request.";
        };
    }

    private static String fingerprint(ErrorReportRequest report) {
        String problem = String.join("\n", report.kind().name(), report.errorType(), report.place(),
                String.valueOf(report.status()), String.join(" ", report.fields()),
                report.positions().stream().findFirst().orElse(""), report.version());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(problem.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
