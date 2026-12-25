package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.exception.FieldException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
class NewPasswords {

    private static final int MAX_BYTES = 72;

    private final PasswordEncoder encoder;
    private final Set<String> common;

    NewPasswords(PasswordEncoder encoder) {
        this.encoder = encoder;
        this.common = readCommon();
    }

    String hash(String password, String email) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw refused("That password is too long. Use a shorter one.");
        }
        String lowercase = password.toLowerCase(Locale.ROOT);
        if (lowercase.equals(email)) {
            throw refused("Don't use your email address as your password.");
        }
        if (common.contains(lowercase)) {
            throw refused("That password is too common. Choose another.");
        }
        return encoder.encode(password);
    }

    private static FieldException refused(String message) {
        return new FieldException("password", message);
    }

    private static Set<String> readCommon() {
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                new ClassPathResource("common-passwords.txt").getInputStream(), StandardCharsets.UTF_8))) {
            return lines.lines().filter(line -> !line.startsWith("#")).collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
