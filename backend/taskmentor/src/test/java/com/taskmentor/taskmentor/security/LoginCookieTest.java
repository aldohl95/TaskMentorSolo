package com.taskmentor.taskmentor.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoginCookieTest {

    @Test
    void onlyTheDevelopmentSetting_leavesOutSecure() {
        assertEquals("login=abc; Path=/api; Secure; HttpOnly; SameSite=Strict", new LoginCookie(true).holding("abc").toString());
        assertEquals("login=abc; Path=/api; HttpOnly; SameSite=Strict", new LoginCookie(false).holding("abc").toString());
    }
}
