package com.siletry.auth;

import com.siletry.common.ApiException;
import com.siletry.common.Phone;
import com.siletry.messaging.OutboundMessageService;
import com.siletry.messaging.gateway.GatewayRouter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

/**
 * 6-digit codes for signup, login and password resets. Sent by email (Resend) and, once Siletry's own
 * WhatsApp number is set up, on WhatsApp too. In test setups with neither, DEV_TOOLS=true returns the
 * code to the client (devCode).
 */
@Service
public class OtpService {

    public static final int EXPIRY_MINUTES = 10;
    public static final int RESEND_SECONDS = 45;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_PER_HOUR = 6;

    /** sentTo: where the code went, for the screen ("an•••@clinic.in" / "+91 98450 ••• 45"). channel: EMAIL, WHATSAPP or BOTH. */
    public record OtpTicket(String ticket, String maskedPhone, int expiresInSeconds, int resendInSeconds, String devCode,
                            String sentTo, String channel) {}

    private final OtpCodeRepository codes;
    private final OutboundMessageService outbound;
    private final GatewayRouter router;
    private final com.siletry.common.EmailService email;
    private final boolean devTools;
    private final SecureRandom random = new SecureRandom();

    public OtpService(OtpCodeRepository codes, OutboundMessageService outbound, GatewayRouter router,
                      com.siletry.common.EmailService email, @Value("${siletry.dev-tools}") boolean devTools) {
        this.codes = codes;
        this.outbound = outbound;
        this.router = router;
        this.email = email;
        this.devTools = devTools;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public OtpTicket send(String rawPhone, OtpCode.Purpose purpose, String payload) {
        return send(rawPhone, null, purpose, payload);
    }

    /** Sends a code to the email and/or mobile. At least one is needed. */
    @Transactional(noRollbackFor = ApiException.class)
    public OtpTicket send(String rawPhone, String toEmail, OtpCode.Purpose purpose, String payload) {
        String phone = Phone.normalize(rawPhone);
        if (phone != null && phone.length() < 11) phone = null;
        String mail = toEmail == null || toEmail.isBlank() ? null : toEmail.trim().toLowerCase();
        if (phone == null && mail == null) throw ApiException.badRequest("Enter a valid email or mobile number");
        // Rate limits are per mobile (or per email for logins without one)
        String key = phone != null ? phone : "email:" + mail;
        LocalDateTime now = LocalDateTime.now();

        codes.findFirstByPhoneOrderByCreatedAtDesc(key).ifPresent(last -> {
            long secs = Duration.between(last.getCreatedAt(), now).getSeconds();
            if (secs < RESEND_SECONDS) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Please wait " + (RESEND_SECONDS - secs) + " seconds before asking for another code");
            }
        });
        if (codes.countByPhoneAndCreatedAtAfter(key, now.minusHours(1)) >= MAX_PER_HOUR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many codes requested. Try again in an hour or use your password.");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        OtpCode o = new OtpCode();
        o.setTicket(UUID.randomUUID().toString());
        o.setPhone(key);
        o.setEmail(mail);
        o.setPurpose(purpose);
        o.setCodeHash(hash(o.getTicket(), code));
        o.setExpiresAt(now.plusMinutes(EXPIRY_MINUTES));
        o.setPayload(payload);
        codes.save(o);

        boolean byEmail = mail != null && email.send(mail, code + " is your Siletry code",
                emailText(code, purpose), emailHtml(code, purpose));
        boolean byWhatsApp = phone != null && router.adminIsReal() && outbound.sendLoginCode(phone, code,
                code + " is your Siletry code. It expires in " + EXPIRY_MINUTES + " minutes. Don't share it with anyone.").ok();

        // Show the code on screen only in test setups that can't deliver it at all.
        // Never in production: anyone could sign in as anyone.
        boolean showCode = devTools && !router.adminIsReal() && !email.isConfigured();
        if (!byEmail && !byWhatsApp && !showCode) {
            throw ApiException.badRequest(mail == null
                    ? "We couldn't send the code. Sign in with your password, or ask the clinic owner to reset it."
                    : "We couldn't send the code. Check the email address, or try again in a minute.");
        }
        String channel = byEmail && byWhatsApp ? "BOTH" : byWhatsApp ? "WHATSAPP" : "EMAIL";
        String sentTo = byEmail && byWhatsApp ? com.siletry.common.EmailService.mask(mail) + " and WhatsApp " + mask(phone)
                : byWhatsApp ? mask(phone) : com.siletry.common.EmailService.mask(mail != null ? mail : "");
        return new OtpTicket(o.getTicket(), phone == null ? null : mask(phone), EXPIRY_MINUTES * 60, RESEND_SECONDS,
                showCode ? code : null, sentTo, channel);
    }

    private static String what(OtpCode.Purpose p) {
        return switch (p) {
            case SIGNUP -> "finish creating your Siletry account";
            case RESET_PASSWORD -> "reset your Siletry password";
            default -> "sign in to Siletry";
        };
    }

    static String emailText(String code, OtpCode.Purpose p) {
        return "Your code is " + code + "\n\nUse it to " + what(p) + ". It expires in " + EXPIRY_MINUTES
                + " minutes.\n\nDidn't ask for this? You can ignore this email. Never share this code with anyone.\n\nSiletry";
    }

    static String emailHtml(String code, OtpCode.Purpose p) {
        return "<div style=\"font-family:Arial,sans-serif;max-width:480px;margin:0 auto;padding:24px;color:#14201b\">"
                + "<p style=\"font-size:18px;font-weight:bold;margin:0 0 16px\">Siletry</p>"
                + "<p style=\"margin:0 0 8px\">Use this code to " + what(p) + ":</p>"
                + "<p style=\"font-size:34px;font-weight:bold;letter-spacing:6px;margin:8px 0 16px\">" + code + "</p>"
                + "<p style=\"color:#5b6b64;margin:0 0 8px\">It expires in " + EXPIRY_MINUTES + " minutes.</p>"
                + "<p style=\"color:#5b6b64;margin:0\">Didn't ask for this? You can ignore this email. Never share this code with anyone.</p>"
                + "</div>";
    }

    /** Sends a fresh code for the same purpose and payload. */
    @Transactional(noRollbackFor = ApiException.class)
    public OtpTicket resend(String ticket) {
        OtpCode old = codes.findByTicket(ticket).orElseThrow(() -> ApiException.badRequest("That code request has expired. Start again."));
        if (old.getConsumedAt() != null) throw ApiException.badRequest("This code was already used");
        String phone = old.getPhone() != null && old.getPhone().startsWith("email:") ? null : old.getPhone();
        return send(phone, old.getEmail(), old.getPurpose(), old.getPayload());
    }

    /** Checks the code. Returns the stored request on success. */
    @Transactional(noRollbackFor = ApiException.class)
    public OtpCode verify(String ticket, String code, OtpCode.Purpose purpose) {
        OtpCode o = codes.findByTicket(ticket).orElseThrow(() -> ApiException.badRequest("That code request has expired. Ask for a new code."));
        if (o.getPurpose() != purpose || o.getConsumedAt() != null) throw ApiException.badRequest("Ask for a new code");
        if (o.getExpiresAt().isBefore(LocalDateTime.now())) throw ApiException.badRequest("This code has expired. Ask for a new one.");
        if (o.getAttempts() >= MAX_ATTEMPTS) throw ApiException.badRequest("Too many wrong tries. Ask for a new code.");
        String clean = code == null ? "" : code.replaceAll("\\D", "");
        if (!MessageDigest.isEqual(hash(ticket, clean).getBytes(StandardCharsets.UTF_8), o.getCodeHash().getBytes(StandardCharsets.UTF_8))) {
            o.setAttempts(o.getAttempts() + 1);
            int left = MAX_ATTEMPTS - o.getAttempts();
            throw ApiException.badRequest(left > 0 ? "That code isn't right. " + left + " tries left." : "Too many wrong tries. Ask for a new code.");
        }
        o.setConsumedAt(LocalDateTime.now());
        return o;
    }

    private static String hash(String salt, String code) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest((salt + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** 919845012345 -> +91 98450 ••• 45 */
    public static String mask(String phone) {
        String p = Phone.pretty(phone);
        if (p == null || p.length() < 8) return p;
        return p.substring(0, p.length() - 6) + " ••• " + p.substring(p.length() - 2);
    }
}
