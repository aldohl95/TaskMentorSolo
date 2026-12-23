package com.taskmentor.taskmentor.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import java.util.Optional;

@Component
public class LoginCookie {

    private static final String NAME = "login";

    private final boolean secure;

    public LoginCookie(@Value("${login.cookie.secure}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie holding(String token) {
        return cookie(token).build();
    }

    public ResponseCookie cleared() {
        return cookie("").maxAge(0).build();
    }

    public Optional<String> tokenIn(HttpServletRequest request) {
        return Optional.ofNullable(WebUtils.getCookie(request, NAME)).map(Cookie::getValue);
    }

    private ResponseCookie.ResponseCookieBuilder cookie(String value) {
        return ResponseCookie.from(NAME, value).path("/api").httpOnly(true).sameSite("Strict").secure(secure);
    }
}
