package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AllowedEmailResponse;
import com.taskmentor.taskmentor.exception.FieldException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.util.CampusTime;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SignUpAccess {

    private static final String ANY = "*";

    private static final String ROWS = "SELECT a.allowed_email_id, a.email, a.added_at, "
            + "EXISTS (SELECT 1 FROM users u WHERE u.email = a.email) FROM allowed_emails a ";

    private final EntityManager entityManager;
    private final List<String> domains;
    private final String supportEmail;
    private final ZoneId campusZone;

    public SignUpAccess(EntityManager entityManager, @Value("${sign-up.email-domains}") List<String> domains,
                        @Value("${support.email}") String supportEmail,
                        @Value("${campus.timezone}") ZoneId campusZone) {
        if (domains.isEmpty() || !domains.stream().allMatch(domain -> domain.equals(ANY) || domain.matches("[a-z0-9.-]+"))) {
            throw new IllegalStateException("SIGN_UP_EMAIL_DOMAINS must list who can sign up, in lowercase and without the @, "
                    + "such as college.edu,students.college.edu. Use * for anyone.");
        }
        if (supportEmail.isBlank()) {
            throw new IllegalStateException("SUPPORT_EMAIL must be the address people write to for help.");
        }
        this.entityManager = entityManager;
        this.domains = domains;
        this.supportEmail = supportEmail.trim();
        this.campusZone = campusZone;
    }

    void check(String email) {
        if (domains.contains(ANY) || domains.contains(email.substring(email.lastIndexOf('@') + 1)) || isAllowed(email)) {
            return;
        }
        String endings = domains.stream().map(domain -> "@" + domain).collect(Collectors.joining(" or "));
        throw new FieldException("email", "Sign up with your college email, ending in " + endings
                + ". To join with another address, email " + supportEmail + ".");
    }

    @Transactional(readOnly = true)
    public List<AllowedEmailResponse> list() {
        return rows(entityManager.createNativeQuery(ROWS + "ORDER BY a.added_at DESC, a.allowed_email_id DESC").getResultList());
    }

    @Transactional
    public AllowedEmailResponse allow(String email, Long adminId, Instant now) {
        entityManager.createNativeQuery("INSERT INTO allowed_emails (email, added_by, added_at) VALUES (:email, :admin, :now) "
                        + "ON CONFLICT (email) DO NOTHING")
                .setParameter("email", email)
                .setParameter("admin", adminId)
                .setParameter("now", now)
                .executeUpdate();
        return rows(entityManager.createNativeQuery(ROWS + "WHERE a.email = :email").setParameter("email", email).getResultList())
                .get(0);
    }

    @Transactional
    public void remove(Long allowedEmailId) {
        int removed = entityManager.createNativeQuery("DELETE FROM allowed_emails WHERE allowed_email_id = :id")
                .setParameter("id", allowedEmailId)
                .executeUpdate();
        if (removed == 0) {
            throw new NotFoundException("That address was already removed");
        }
    }

    private boolean isAllowed(String email) {
        return !entityManager.createNativeQuery("SELECT 1 FROM allowed_emails WHERE email = :email")
                .setParameter("email", email).getResultList().isEmpty();
    }

    private List<AllowedEmailResponse> rows(List<?> found) {
        return found.stream().map(Object[].class::cast)
                .map(row -> new AllowedEmailResponse(((Number) row[0]).longValue(), (String) row[1],
                        CampusTime.at((Instant) row[2], campusZone), (Boolean) row[3]))
                .toList();
    }
}
