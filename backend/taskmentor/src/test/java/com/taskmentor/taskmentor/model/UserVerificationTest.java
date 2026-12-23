package com.taskmentor.taskmentor.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserVerificationTest {

    @Test
    void verifyingAgain_keepsTheFirstTime() {
        User maya = new User();
        assertFalse(maya.isEmailVerified());

        maya.verifyEmail(Instant.parse("2027-01-04T18:00:00Z"));
        maya.verifyEmail(Instant.parse("2027-01-05T09:00:00Z"));

        assertTrue(maya.isEmailVerified());
        assertEquals(Instant.parse("2027-01-04T18:00:00Z"), maya.getEmailVerifiedAt());
    }
}
