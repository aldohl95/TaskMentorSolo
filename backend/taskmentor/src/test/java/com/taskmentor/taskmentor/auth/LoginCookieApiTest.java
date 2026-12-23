package com.taskmentor.taskmentor.auth;

import com.taskmentor.taskmentor.IntegrationTest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginCookieApiTest extends IntegrationTest {

    private static final String LOGIN_COOKIE =
            "login=[\\w-]+\\.[\\w-]+\\.[\\w-]+; Path=/api; Secure; HttpOnly; SameSite=Strict";

    @Value("${jwt.secret}")
    private String secret;

    @Test
    void signingUpAndLoggingIn_setACookieThatPageScriptsCannotRead_andThatEndsWithTheBrowser() throws Exception {
        String email = uniqueEmail();

        assertSetsTheLoginCookie(signUp(email).andExpect(status().isCreated()));
        assertSetsTheLoginCookie(login(email, "password123").andExpect(status().isOk()));
    }

    @Test
    void theReplySaysWhenTheLoginRunsOut_becauseThePageCannotReadTheCookie() throws Exception {
        String email = uniqueEmail();
        for (ResultActions reply : List.of(signUp(email), login(email, "password123"))) {
            String payload = new String(Base64.getUrlDecoder().decode(tokenIn(reply).split("\\.")[1]), StandardCharsets.UTF_8);
            Instant runsOut = Instant.ofEpochSecond(objectMapper.readTree(payload).get("exp").asLong());

            reply.andExpect(jsonPath("$.expiresAt").value(runsOut.toString()));
        }
    }

    @Test
    void theSameTokenInAnAuthorizationHeader_isNotALogin() throws Exception {
        mockMvc.perform(get("/api/auth/email-verification")
                        .header("Authorization", "Bearer " + register("STUDENT").token()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aFailedSignUpOrLogin_setsNoCookie() throws Exception {
        String email = uniqueEmail();
        signUp(email).andExpect(status().isCreated());

        assertEquals(List.of(), cookiesIn(signUp(email).andExpect(status().isConflict())));
        assertEquals(List.of(), cookiesIn(login(email, "wrong-password").andExpect(status().isUnauthorized())));
    }

    @Test
    void anOldOrBrokenCookie_neverBlocksLoggingInAgain() throws Exception {
        String email = uniqueEmail();
        signUp(email).andExpect(status().isCreated());

        doPost("/api/auth/login", new Session("not.a.jwt", 0, "x"), Map.of("email", email, "password", "password123"))
                .andExpect(status().isOk());
    }

    @Test
    void loggingOut_clearsTheCookie_evenWithoutAWorkingLogin() throws Exception {
        for (Session as : new Session[] {register("STUDENT"), expiredLogin(), new Session("not.a.jwt", 0, "x"), null}) {
            assertClearsTheLoginCookie(doPost("/api/auth/logout", as, Map.of()).andExpect(status().isNoContent()));
        }
    }

    @Test
    void onlyACompletedPasswordReset_clearsTheCookie() throws Exception {
        Session maya = register("STUDENT");

        assertEquals(List.of(), cookiesIn(reset("not-a-link", "a-new-password").andExpect(status().isBadRequest())));
        assertClearsTheLoginCookie(
                reset(resetLinkSentTo(maya.email()), "a-new-password").andExpect(status().isNoContent()));
    }

    private Session expiredLogin() throws Exception {
        Session maya = register("STUDENT");
        String token = Jwts.builder().subject(maya.email()).expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        return new Session(token, maya.userId(), maya.email());
    }

    private static void assertClearsTheLoginCookie(ResultActions reply) {
        List<String> cookies = cookiesIn(reply);
        assertEquals(1, cookies.size(), cookies.toString());
        assertTrue(cookies.get(0).matches("login=; Path=/api; Max-Age=0; Expires=[^;]+; Secure; HttpOnly; SameSite=Strict"),
                cookies.get(0));
    }

    private static void assertSetsTheLoginCookie(ResultActions reply) {
        List<String> cookies = cookiesIn(reply);
        assertEquals(1, cookies.size(), cookies.toString());
        assertTrue(cookies.get(0).matches(LOGIN_COOKIE), cookies.get(0));
    }

    private static List<String> cookiesIn(ResultActions reply) {
        return reply.andReturn().getResponse().getHeaders("Set-Cookie");
    }

    private static String uniqueEmail() {
        return "cookie." + UUID.randomUUID() + "@example.com";
    }
}
