package com.taskmentor.taskmentor.util;

import com.taskmentor.taskmentor.enums.Role;
import com.taskmentor.taskmentor.security.AuthUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private static final String SECRET = "test-secret-that-is-definitely-longer-than-32-bytes";
    private static final String OTHER_SECRET = "a-completely-different-secret-also-over-32-bytes!!";

    private static JwtUtil jwt(String secret, long expirationMs) {
        JwtUtil util = new JwtUtil(secret, expirationMs);
        util.init();
        return util;
    }

    @Test
    void roundTripsEmailAndRole() {
        JwtUtil util = jwt(SECRET, 60_000);
        String token = util.generateToken("student@college.edu", "STUDENT");

        assertEquals("student@college.edu", util.extractEmail(token));
        assertEquals("STUDENT", util.extractRole(token));
        assertTrue(util.validateToken(token, user("student@college.edu", null)));
        assertFalse(util.validateToken(token, user("someone-else@college.edu", null)));
    }

    @Test
    void aTokenIssuedBeforeThePasswordChanged_isNoLongerValid() {
        JwtUtil util = jwt(SECRET, 60_000);
        String token = util.generateToken("maya@college.edu", "STUDENT");

        assertFalse(util.validateToken(token, user("maya@college.edu", issuedAt(util, token).plusSeconds(1))));
    }

    @Test
    void aTokenIssuedInTheSameSecondAsTheChange_orLater_isValid() {
        JwtUtil util = jwt(SECRET, 60_000);
        String token = util.generateToken("maya@college.edu", "STUDENT");

        assertTrue(util.validateToken(token, user("maya@college.edu", issuedAt(util, token))));
        assertTrue(util.validateToken(token, user("maya@college.edu", issuedAt(util, token).minusSeconds(1))));
    }

    @Test
    void aUserWhoNeverChangedTheirPassword_keepsEveryValidToken() {
        JwtUtil util = jwt(SECRET, 60_000);
        String token = util.generateToken("maya@college.edu", "STUDENT");

        assertTrue(util.validateToken(token, user("maya@college.edu", null)));
    }

    private static AuthUser user(String email, Instant passwordChangedAt) {
        return new AuthUser(1L, email, "hash", Set.of(Role.STUDENT), passwordChangedAt, true);
    }

    private static Instant issuedAt(JwtUtil util, String token) {
        return util.extractClaim(token, Claims::getIssuedAt).toInstant();
    }

    @Test
    void rejectsATokenWhoseSignatureDoesNotMatch() {
        JwtUtil util = jwt(SECRET, 60_000);
        String forged = jwt(OTHER_SECRET, 60_000).generateToken("mentor@example.com", "MENTOR");
        String token = util.generateToken("student@college.edu", "STUDENT");
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThrows(JwtException.class, () -> util.extractEmail(forged));
        assertThrows(JwtException.class, () -> util.extractEmail(tampered));
    }

    @Test
    void rejectsExpiredToken() {
        JwtUtil util = jwt(SECRET, -1_000);
        String expired = util.generateToken("student@college.edu", "STUDENT");

        assertThrows(JwtException.class, () -> util.extractEmail(expired));
    }

    @Test
    void refusesToStartWithMissingWeakOrLeakedSecret() {
        assertThrows(IllegalStateException.class, () -> jwt("", 60_000));
        assertThrows(IllegalStateException.class, () -> jwt("too-short", 60_000));
        assertThrows(IllegalStateException.class,
                () -> jwt("your-secret-key-here-make-it-long-and-secure-at-least-256-bits", 60_000));
    }
}
