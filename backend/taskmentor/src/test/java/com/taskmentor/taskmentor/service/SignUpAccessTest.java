package com.taskmentor.taskmentor.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SignUpAccessTest {

    @Test
    void aStar_letsAnyAddressJoin() {
        SignUpAccess access = new SignUpAccess(null, List.of("*"), "help@college.edu", ZoneOffset.UTC);

        assertDoesNotThrow(() -> access.check("kim@elsewhere.org"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "@college.edu", "college.edu *"})
    void theServerDoesNotStart_withASettingThatIsMissingOrWrong(String domain) {
        assertThrows(IllegalStateException.class, () -> new SignUpAccess(null, List.of(domain), "help@college.edu", ZoneOffset.UTC));
        assertThrows(IllegalStateException.class, () -> new SignUpAccess(null, List.of(), "help@college.edu", ZoneOffset.UTC));
        assertThrows(IllegalStateException.class, () -> new SignUpAccess(null, List.of("college.edu"), " ", ZoneOffset.UTC));
    }
}
