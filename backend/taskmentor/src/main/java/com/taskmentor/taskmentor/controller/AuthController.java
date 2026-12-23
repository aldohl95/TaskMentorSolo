package com.taskmentor.taskmentor.controller;

import com.taskmentor.taskmentor.dto.AuthResponse;
import com.taskmentor.taskmentor.dto.EmailVerificationResponse;
import com.taskmentor.taskmentor.dto.ForgotPasswordRequest;
import com.taskmentor.taskmentor.dto.LoginRequest;
import com.taskmentor.taskmentor.dto.RegisterRequest;
import com.taskmentor.taskmentor.dto.ResetPasswordRequest;
import com.taskmentor.taskmentor.dto.VerifyEmailRequest;
import com.taskmentor.taskmentor.dto.VerifyEmailResponse;
import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.security.LoginCookie;
import com.taskmentor.taskmentor.service.AuthService;
import com.taskmentor.taskmentor.service.EmailVerification;
import com.taskmentor.taskmentor.service.NewLogin;
import com.taskmentor.taskmentor.service.PasswordReset;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final PasswordReset passwordReset;
    private final EmailVerification emailVerification;
    private final LoginCookie loginCookie;

    public AuthController(AuthService authService, PasswordReset passwordReset, EmailVerification emailVerification,
                          LoginCookie loginCookie) {
        this.authService = authService;
        this.passwordReset = passwordReset;
        this.emailVerification = emailVerification;
        this.loginCookie = loginCookie;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return loggedIn(HttpStatus.CREATED, authService.register(request, Instant.now()));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return loggedIn(HttpStatus.OK, authService.login(request, Instant.now()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return loggedOut();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordReset.requestLink(request.email(), Instant.now());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordReset.reset(request.token(), request.password(), Instant.now());
        return loggedOut();
    }

    @GetMapping("/email-verification")
    public EmailVerificationResponse verificationStatus(@AuthenticationPrincipal AuthUser me) {
        return new EmailVerificationResponse(me.emailVerified());
    }

    @PostMapping("/email-verification")
    public ResponseEntity<Void> sendVerificationEmail(@AuthenticationPrincipal AuthUser me) {
        emailVerification.sendLink(me.userId(), Instant.now());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/verify-email")
    public VerifyEmailResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request,
                                           @AuthenticationPrincipal AuthUser me) {
        return new VerifyEmailResponse(emailVerification.verify(me.userId(), request.token(), Instant.now()));
    }

    private ResponseEntity<AuthResponse> loggedIn(HttpStatus status, NewLogin login) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, loginCookie.holding(login.token()).toString())
                .body(login.details());
    }

    private ResponseEntity<Void> loggedOut() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, loginCookie.cleared().toString()).build();
    }
}
