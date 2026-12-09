package com.siletry.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Transactional email through Resend's HTTP API (login and signup codes, password resets).
 * Off until RESEND_API_KEY is set; then everything goes out from EMAIL_FROM.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final URI RESEND = URI.create("https://api.resend.com/emails");

    private final String apiKey;
    private final String from;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public EmailService(@Value("${siletry.email.resend-api-key:}") String apiKey,
                        @Value("${siletry.email.from:Siletry <no-reply@siletry.com>}") String from,
                        ObjectMapper mapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.from = from;
        this.mapper = mapper;
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    /** Sends one email. Returns false (and logs why) instead of throwing. */
    public boolean send(String to, String subject, String text, String html) {
        if (!isConfigured() || to == null || to.isBlank()) return false;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("from", from);
            body.put("to", List.of(to.trim()));
            body.put("subject", subject);
            body.put("text", text);
            if (html != null) body.put("html", html);
            HttpRequest req = HttpRequest.newBuilder(RESEND)
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 == 2) return true;
            log.warn("Resend refused email to {}: {} {}", mask(to), res.statusCode(), res.body());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            log.warn("Couldn't send email to {}: {}", mask(to), e.getMessage());
            return false;
        }
    }

    /** "anitha@nandiniclinic.in" -> "an•••@nandiniclinic.in" */
    public static String mask(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        if (at <= 0) return "•••";
        String name = email.substring(0, at);
        return name.substring(0, Math.min(2, name.length())) + "•••" + email.substring(at);
    }
}
