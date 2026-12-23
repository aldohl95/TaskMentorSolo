package com.taskmentor.taskmentor.model;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UserEmailTest {

    @Test
    void normalizeEmail_trimsThenLowercases() {
        assertEquals("maya@college.edu", User.normalizeEmail(" Maya@College.EDU "));
    }

    @Test
    void normalizeEmail_leavesNullForValidationToReport() {
        assertNull(User.normalizeEmail(null));
    }

    @Test
    void setEmail_storesTheCleanedForm() {
        User user = new User();

        user.setEmail(" Maya@College.EDU ");

        assertEquals("maya@college.edu", user.getEmail());
    }

    @Test
    void normalizeEmail_ignoresTheServersLocale() {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            assertEquals("ilias@college.edu", User.normalizeEmail("ILIAS@College.edu"));
        } finally {
            Locale.setDefault(before);
        }
    }
}
