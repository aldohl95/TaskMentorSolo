package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.VerifyEmailResponse.Result;
import com.taskmentor.taskmentor.enums.LinkPurpose;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.exception.TooManyRequestsException;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class EmailVerification {

    private final UserRepository userRepository;
    private final OneTimeLinks links;
    private final AccountEmails emails;
    private final EmailOutbox outbox;

    EmailVerification(UserRepository userRepository, OneTimeLinks links, AccountEmails emails, EmailOutbox outbox) {
        this.userRepository = userRepository;
        this.links = links;
        this.emails = emails;
        this.outbox = outbox;
    }

    @Transactional
    public void sendLink(Long userId, Instant now) {
        User user = found(userRepository.findById(userId));
        if (user.isEmailVerified()) {
            throw new ConflictException("Your email is already verified.");
        }
        String token = links.issue(user, LinkPurpose.VERIFY_EMAIL, now)
                .orElseThrow(() -> new TooManyRequestsException("We've sent " + LinkPurpose.VERIFY_EMAIL.maxPerHour()
                        + " emails in the last hour. Check your spam folder, or try again later."));
        outbox.add(emails.verifyLink(user.getEmail(), token), now);
    }

    @Transactional
    public Result verify(Long userId, String token, Instant now) {
        User user = found(userRepository.findByIdForUpdate(userId));
        Optional<User> owner = links.use(LinkPurpose.VERIFY_EMAIL, token, now);
        if (owner.isPresent() && !owner.get().getUserId().equals(userId)) {
            // Must throw: the rollback is what leaves the owner's link unused.
            throw new ConflictException("This link is for a different account. "
                    + "Log out, then log in with the address the email was sent to.");
        }
        if (user.isEmailVerified()) {
            return Result.ALREADY_VERIFIED;
        }
        if (owner.isEmpty()) {
            throw OneTimeLinks.refused();
        }
        user.verifyEmail(now);
        return Result.VERIFIED;
    }

    private static User found(Optional<User> user) {
        return user.orElseThrow(() -> new NotFoundException("User not found"));
    }
}
