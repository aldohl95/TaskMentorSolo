package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.LinkPurpose;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class PasswordReset {

    private final UserRepository userRepository;
    private final OneTimeLinks links;
    private final AccountEmails emails;
    private final EmailOutbox outbox;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttempts loginAttempts;

    PasswordReset(UserRepository userRepository, OneTimeLinks links, AccountEmails emails, EmailOutbox outbox,
                  PasswordEncoder passwordEncoder, LoginAttempts loginAttempts) {
        this.userRepository = userRepository;
        this.links = links;
        this.emails = emails;
        this.outbox = outbox;
        this.passwordEncoder = passwordEncoder;
        this.loginAttempts = loginAttempts;
    }

    @Transactional
    public void requestLink(String email, Instant now) {
        userRepository.findByEmail(email).ifPresent(user -> links.issue(user, LinkPurpose.PASSWORD_RESET, now)
                .ifPresent(token -> outbox.add(emails.resetLink(user.getEmail(), token), now)));
    }

    @Transactional
    public void reset(String token, String newPassword, Instant now) {
        User user = links.use(LinkPurpose.PASSWORD_RESET, token, now)
                .orElseThrow(OneTimeLinks::refused);
        user.changePassword(passwordEncoder.encode(newPassword), now);
        user.verifyEmail(now);
        loginAttempts.clear(user.getEmail());
        outbox.add(emails.passwordChanged(user.getEmail(), now), now);
    }
}
