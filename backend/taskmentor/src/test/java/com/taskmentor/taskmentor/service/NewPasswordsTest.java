package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.exception.FieldException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NewPasswordsTest {

    private static final String EMAIL = "maya.lee@college.edu";

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final NewPasswords passwords = new NewPasswords(encoder);

    private void refused(String password, String message) {
        FieldException refused = assertThrows(FieldException.class, () -> passwords.hash(password, EMAIL), password);
        assertEquals("password", refused.getField());
        assertEquals(message, refused.getMessage());
    }

    private void accepted(String password) {
        assertTrue(encoder.matches(password, passwords.hash(password, EMAIL)));
    }

    @Test
    void refusesWhatTheHashCannotHold_insteadOfCrashing() {
        accepted("a".repeat(71) + "b");
        refused("a".repeat(72) + "b", "That password is too long. Use a shorter one.");
        refused("é".repeat(40), "That password is too long. Use a shorter one.");
    }

    @Test
    void refusesCommonPasswords_whateverTheCapitals() {
        refused("123456789012", "That password is too common. Choose another.");
        refused("PassWord1234", "That password is too common. Choose another.");
    }

    @Test
    void refusesThePersonsOwnEmail() {
        refused("Maya.Lee@college.edu", "Don't use your email address as your password.");
    }
}
