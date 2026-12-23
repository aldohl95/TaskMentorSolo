package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.LinkPurpose;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Component
class OneTimeLinks {

    private static final Logger log = LoggerFactory.getLogger(OneTimeLinks.class);

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final Duration KEEP_EXPIRED = Duration.ofDays(30);

    private final EntityManager entityManager;
    private final UserRepository userRepository;

    OneTimeLinks(EntityManager entityManager, UserRepository userRepository) {
        this.entityManager = entityManager;
        this.userRepository = userRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    Optional<String> issue(User user, LinkPurpose purpose, Instant now) {
        Number issuedLastHour = (Number) entityManager.createNativeQuery("SELECT count(*) FROM one_time_links "
                        + "WHERE user_id = :user AND purpose = :purpose AND created_at > :since")
                .setParameter("user", user.getUserId())
                .setParameter("purpose", purpose.name())
                .setParameter("since", now.minus(Duration.ofHours(1)))
                .getSingleResult();
        if (issuedLastHour.intValue() >= purpose.maxPerHour()) {
            log.info("Link not issued: user {} reached the hourly limit for {}", user.getUserId(), purpose);
            return Optional.empty();
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        entityManager.createNativeQuery("INSERT INTO one_time_links (user_id, purpose, secret_hash, created_at, "
                        + "expires_at) VALUES (:user, :purpose, :hash, :now, :expires)")
                .setParameter("user", user.getUserId())
                .setParameter("purpose", purpose.name())
                .setParameter("hash", hash(token))
                .setParameter("now", now)
                .setParameter("expires", now.plus(purpose.lifetime()))
                .executeUpdate();
        return Optional.of(token);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    Optional<User> use(LinkPurpose purpose, String token, Instant now) {
        List<?> users = entityManager.createNativeQuery("UPDATE one_time_links SET used_at = :now "
                        + "WHERE purpose = :purpose AND used_at IS NULL AND user_id = (SELECT user_id FROM one_time_links "
                        + "WHERE secret_hash = :hash AND purpose = :purpose AND used_at IS NULL AND expires_at > :now) "
                        + "RETURNING user_id")
                .setParameter("now", now)
                .setParameter("purpose", purpose.name())
                .setParameter("hash", hash(token))
                .getResultList();
        return users.stream().findFirst().flatMap(id -> userRepository.findById(((Number) id).longValue()));
    }

    static BadRequestException refused() {
        return new BadRequestException("This link has expired or was already used.");
    }

    @Transactional
    void deleteOld(Instant now) {
        entityManager.createNativeQuery("DELETE FROM one_time_links WHERE expires_at <= :cutoff")
                .setParameter("cutoff", now.minus(KEEP_EXPIRED))
                .executeUpdate();
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
