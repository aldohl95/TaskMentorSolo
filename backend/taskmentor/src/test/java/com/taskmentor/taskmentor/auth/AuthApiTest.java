package com.taskmentor.taskmentor.auth;

import com.taskmentor.taskmentor.IntegrationTest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends IntegrationTest {

    private static final String TEST_SECRET = "test-only-signing-secret-long-enough-for-hs256-0123456789abcdef";

    @Autowired
    private JdbcTemplate jdbc;

    private static String uniqueEmail() {
        return "auth." + UUID.randomUUID() + "@example.com";
    }

    @Test
    void register_returns201WithTheCookieRoleAndRoles() throws Exception {
        doPost("/api/auth/register", null, newAccount(uniqueEmail(), PASSWORD, "student"))
                .andExpect(status().isCreated())
                .andExpect(cookie().value("login", not(emptyString())))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("STUDENT"))
                .andExpect(jsonPath("$.userId").isNumber());
    }

    @ParameterizedTest
    @CsvSource(nullValues = "missing", value = {
            "false, 1, adult", "missing, 1, adult", "true, missing, noticeVersion", "true, 0, noticeVersion"})
    void register_needsBothAgreements_orThereIsNoAccount(Boolean adult, Integer noticeVersion, String refused) throws Exception {
        String email = uniqueEmail();
        Map<String, Object> request = new HashMap<>(newAccount(email, PASSWORD, "STUDENT"));
        request.put("adult", adult);
        request.put("noticeVersion", noticeVersion);

        doPost("/api/auth/register", null, request).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + refused).exists())
                .andExpect(jsonPath("$.errors.length()").value(1));

        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email));
    }

    @Test
    void register_recordsWhichNoticeWasAgreedToAndWhen_untilTheAccountIsDeleted() throws Exception {
        String email = uniqueEmail();
        Map<String, Object> request = new HashMap<>(newAccount(email, PASSWORD, "MENTOR"));
        request.put("noticeVersion", 3);
        Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        long userId = body(doPost("/api/auth/register", null, request).andExpect(status().isCreated())).get("userId").asLong();

        Map<String, Object> agreement = jdbc.queryForMap("SELECT * FROM notice_agreements WHERE user_id = ?", userId);
        assertEquals(3, agreement.get("notice_version"));
        Instant agreedAt = ((Timestamp) agreement.get("agreed_at")).toInstant();
        assertTrue(!agreedAt.isBefore(before) && !agreedAt.isAfter(Instant.now()), agreedAt + " is not when they signed up");

        jdbc.update("DELETE FROM users WHERE user_id = ?", userId);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM notice_agreements WHERE user_id = ?", Integer.class, userId));
    }

    @Test
    void register_storesABcryptHash_neverThePassword() throws Exception {
        Session user = register("STUDENT");

        String stored = jdbc.queryForObject("SELECT password FROM users WHERE user_id = ?", String.class, user.userId());

        assertTrue(stored.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$"), "the stored password is not a bcrypt hash");
    }

    @Test
    void register_duplicateEmail_returns409ProblemDetail() throws Exception {
        String email = uniqueEmail();
        Map<String, Object> request = newAccount(email, PASSWORD, "STUDENT");
        doPost("/api/auth/register", null, request).andExpect(status().isCreated());

        doPost("/api/auth/register", null, request)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Email already registered. Log in or reset your password."));
    }

    @Test
    void register_storesTheEmailTrimmedAndLowercase() throws Exception {
        String email = uniqueEmail();

        doPost("/api/auth/register", null,
                newAccount(" " + email.toUpperCase() + " ", PASSWORD, "STUDENT"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void login_acceptsAnyCapitalsAndSurroundingSpaces() throws Exception {
        String email = uniqueEmail();
        doPost("/api/auth/register", null, newAccount(email, PASSWORD, "STUDENT"))
                .andExpect(status().isCreated());

        doPost("/api/auth/login", null, Map.of("email", " " + email.toUpperCase() + " ", "password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void register_sameEmailInOtherCapitals_returns409() throws Exception {
        String email = uniqueEmail();
        doPost("/api/auth/register", null, newAccount(email, PASSWORD, "STUDENT"))
                .andExpect(status().isCreated());

        doPost("/api/auth/register", null,
                newAccount(" " + email.toUpperCase() + " ", PASSWORD, "MENTOR"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email already registered. Log in or reset your password."));
    }

    @Test
    void register_nonAsciiEmail_canSignUpAndLogIn() throws Exception {
        UUID id = UUID.randomUUID();
        String typed = "ZO\u00CB." + id + "@College.edu";
        String stored = "zo\u00EB." + id + "@college.edu";

        doPost("/api/auth/register", null, newAccount(typed, PASSWORD, "STUDENT"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(stored));
        doPost("/api/auth/login", null, Map.of("email", typed, "password", PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void register_invalidBody_returns400WithFieldErrors() throws Exception {
        doPost("/api/auth/register", null, newAccount("nope", "123", "STUDENT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.email").value("Invalid email format"))
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void aNewPassword_needs12Characters_andNotACommonOne_atSignUpAndReset() throws Exception {
        String email = uniqueEmail();
        for (String refused : List.of("elevenchars", "password1234")) {
            doPost("/api/auth/register", null, newAccount(email, refused, "STUDENT"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        }
        doPost("/api/auth/register", null, newAccount(email, "twelve chars", "STUDENT"))
                .andExpect(status().isCreated());

        String link = resetLinkSentTo(email);
        for (String refused : List.of("elevenchars", "password1234")) {
            reset(link, refused).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        }
        reset(link, "another12345").andExpect(status().isNoContent());
    }

    @Test
    void register_cannotChooseAnUnknownRole() throws Exception {
        doPost("/api/auth/register", null, newAccount(uniqueEmail(), PASSWORD, "ADMIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.role").exists());
    }

    @Test
    void register_malformedJson_returns400() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/register")
                        .header("Origin", OUR_ORIGIN)
                        .contentType("application/json").content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void login_withCorrectPassword_returns200WithTheCookieRoleAndRoles() throws Exception {
        for (String role : new String[] {"STUDENT", "MENTOR"}) {
            Session user = register(role);

            doPost("/api/auth/login", null, Map.of("email", user.email(), "password", PASSWORD))
                    .andExpect(status().isOk())
                    .andExpect(cookie().value("login", not(emptyString())))
                    .andExpect(jsonPath("$.token").doesNotExist())
                    .andExpect(jsonPath("$.role").value(role))
                    .andExpect(jsonPath("$.roles.length()").value(1))
                    .andExpect(jsonPath("$.roles[0]").value(role));
        }
    }

    @Test
    void login_wrongPasswordAndUnknownEmail_bothReturn401WithTheSameMessage() throws Exception {
        String email = uniqueEmail();
        doPost("/api/auth/register", null, newAccount(email, PASSWORD, "STUDENT"))
                .andExpect(status().isCreated());

        doPost("/api/auth/login", null, Map.of("email", email, "password", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));

        doPost("/api/auth/login", null, Map.of("email", uniqueEmail(), "password", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void protectedEndpoint_withGarbageToken_returns401() throws Exception {
        doGet("/api/tasks", new Session("not.a.jwt", 0, "x")).andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withTamperedToken_returns401() throws Exception {
        Session real = register("STUDENT");
        String tampered = real.token().substring(0, real.token().length() - 3) + "abc";

        doGet("/api/tasks", new Session(tampered, real.userId(), real.email())).andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withExpiredToken_returns401() throws Exception {
        Session real = register("STUDENT");
        // Correctly signed with the test secret (application-test.properties), but already expired.
        String expired = Jwts.builder()
                .subject(real.email())
                .claim("role", "STUDENT")
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        doGet("/api/tasks", new Session(expired, real.userId(), real.email())).andExpect(status().isUnauthorized());
    }

    @Test
    void errorResponses_doNotLeakInternals() throws Exception {
        doGet("/api/tasks/999999", register("STUDENT"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("SELECT"))));
    }
}
