package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AuthResponse;
import com.taskmentor.taskmentor.dto.LoginRequest;
import com.taskmentor.taskmentor.dto.RegisterRequest;
import com.taskmentor.taskmentor.enums.Role;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.model.NoticeAgreement;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.repository.NoticeAgreementRepository;
import com.taskmentor.taskmentor.repository.UserRepository;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.util.JwtUtil;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Stream;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final NoticeAgreementRepository noticeAgreementRepository;
    private final SignUpAccess signUpAccess;
    private final NewPasswords newPasswords;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;
    private final EmailVerification emailVerification;
    private final LoginAttempts loginAttempts;

    public AuthService(UserRepository userRepository, NoticeAgreementRepository noticeAgreementRepository,
                       SignUpAccess signUpAccess, NewPasswords newPasswords, JwtUtil jwtUtil,
                       AuthenticationManager authenticationManager, EmailVerification emailVerification,
                       LoginAttempts loginAttempts) {
        this.userRepository = userRepository;
        this.noticeAgreementRepository = noticeAgreementRepository;
        this.signUpAccess = signUpAccess;
        this.newPasswords = newPasswords;
        this.jwtUtil = jwtUtil;
        this.authenticationManager = authenticationManager;
        this.emailVerification = emailVerification;
        this.loginAttempts = loginAttempts;
    }

    @Transactional
    public NewLogin register(RegisterRequest request, Instant now) {
        signUpAccess.check(request.getEmail());
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email already registered. Log in or reset your password.");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setPassword(newPasswords.hash(request.getPassword(), request.getEmail()));
        user.addRole(Role.valueOf(request.getRole().toUpperCase()));
        user = userRepository.save(user);
        noticeAgreementRepository.save(new NoticeAgreement(user.getUserId(), request.getNoticeVersion(), now));
        emailVerification.sendLink(user.getUserId(), now);

        return newLogin(user.getEmail(), user.getRoles(), user.getUserId(), user.isEmailVerified());
    }

    public NewLogin login(LoginRequest request, Instant now) {
        loginAttempts.countOrRefuse(request.getEmail(), now);
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
        AuthUser user = (AuthUser) authentication.getPrincipal();
        loginAttempts.clear(user.email());

        return newLogin(user.email(), user.roles(), user.userId(), user.emailVerified());
    }

    private NewLogin newLogin(String email, Set<Role> roles, Long userId, boolean emailVerified) {
        String primaryRole = primaryRole(roles);
        String token = jwtUtil.generateToken(email, primaryRole);
        return new NewLogin(token,
                new AuthResponse(email, primaryRole, roles, userId, emailVerified, jwtUtil.extractExpiry(token)));
    }

    private static String primaryRole(Set<Role> roles) {
        return Stream.of(Role.ADMIN, Role.MENTOR, Role.STUDENT)
                .filter(roles::contains)
                .findFirst()
                .map(Role::name)
                .orElse(null);
    }
}
