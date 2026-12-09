package com.siletry.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Signup with a password, sign in, forget it, reset it on WhatsApp, sign in with the new one. */
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowIntegrationTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("siletry.seed-demo", () -> "false");
        r.add("siletry.dev-tools", () -> "true"); // codes come back as devCode (no real WhatsApp in tests)
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AppUserRepository users;

    @Test
    void signupForgotAndResetPassword() throws Exception {
        String mobile = "9" + String.format("%09d", new Random().nextInt(1_000_000_000));
        String email = "owner" + mobile + "@example.in";

        // Weak password and bad mobile are refused
        call("/api/auth/signup/start", Map.of("name", "Dr Test", "email", email, "phone", mobile,
                "clinicName", "Test Clinic", "doctorCount", 1, "password", "short"), status().isBadRequest());
        call("/api/auth/signup/start", Map.of("name", "Dr Test", "email", email, "phone", "12345",
                "clinicName", "Test Clinic", "doctorCount", 1, "password", "goodpass1"), status().isBadRequest());

        JsonNode t = call("/api/auth/signup/start", Map.of("name", "Dr Test", "email", email, "phone", mobile,
                "clinicName", "Test Clinic", "doctorCount", 1, "password", "goodpass1"), status().isOk());
        JsonNode signed = call("/api/auth/signup/verify",
                Map.of("ticket", t.get("ticket").asText(), "code", t.get("devCode").asText()), status().isOk());
        assertThat(t.get("channel").asText()).isEqualTo("EMAIL");
        assertThat(t.get("sentTo").asText()).startsWith("ow").contains("@example.in");
        assertThat(signed.get("token").asText()).isNotBlank();
        // The plain password was never stored with the pending signup
        assertThat(users.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash()).doesNotStartWith("{nopass}");

        call("/api/auth/login", Map.of("identifier", email, "password", "goodpass1"), status().isOk());
        call("/api/auth/login", Map.of("identifier", mobile, "password", "goodpass1"), status().isOk());

        // Same mobile can't sign up twice
        call("/api/auth/signup/start", Map.of("name", "Someone", "email", "x" + email, "phone", mobile,
                "clinicName", "Other", "doctorCount", 1, "password", "goodpass1"), status().isConflict());

        Thread.sleep(OtpService.RESEND_SECONDS * 1000L + 500); // codes to one number are spaced out
        JsonNode r = call("/api/auth/password/forgot", Map.of("identifier", email), status().isOk());
        call("/api/auth/password/reset", Map.of("ticket", r.get("ticket").asText(), "code", "000000",
                "newPassword", "newpass22"), status().isBadRequest());
        JsonNode reset = call("/api/auth/password/reset", Map.of("ticket", r.get("ticket").asText(),
                "code", r.get("devCode").asText(), "newPassword", "newpass22"), status().isOk());
        assertThat(reset.get("token").asText()).isNotBlank();

        call("/api/auth/login", Map.of("identifier", email, "password", "goodpass1"), status().isUnauthorized());
        call("/api/auth/login", Map.of("identifier", email, "password", "newpass22"), status().isOk());
    }

    private JsonNode call(String url, Map<String, ?> body, ResultMatcher expect) throws Exception {
        String out = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(expect).andReturn().getResponse().getContentAsString();
        return out.isBlank() ? json.createObjectNode() : json.readTree(out);
    }
}
