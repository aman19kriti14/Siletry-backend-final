package com.siletry.queue;

import com.siletry.clinic.Clinic;
import com.siletry.clinic.ClinicRepository;
import com.siletry.common.ApiException;
import com.siletry.queue.QueueDtos.QueueEntry;
import com.siletry.queue.QueueDtos.QueueView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Waiting-room TV. Shows each doctor's current token and who's next. Opened on a
 * TV with a secret link, no login, so it only ever shows token + name (as the
 * clinic chose), never phone numbers or reasons.
 */
@Service
public class DisplayService {

    private static final int NEXT_SHOWN = 3;
    private static final String CODE_CHARS = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    public record DisplayPatient(Integer token, String name, boolean emergency) {}

    public record DisplayDoctor(Long doctorId, String doctorName, DisplayPatient current,
                                LocalDateTime calledAt, List<DisplayPatient> next, int waitingCount) {}

    public record DisplayView(String clinicName, String nameMode, List<String> languages,
                              List<DisplayDoctor> doctors, LocalDateTime serverTime) {}

    public record DisplaySettings(String code, String nameMode) {}

    private final ClinicRepository clinics;
    private final QueueService queue;

    public DisplayService(ClinicRepository clinics, QueueService queue) {
        this.clinics = clinics;
        this.queue = queue;
    }

    @Transactional(readOnly = true)
    public DisplayView view(String code) {
        if (code == null || code.length() < 8) throw ApiException.notFound("Display");
        Clinic c = clinics.findByDisplayCode(code.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> ApiException.notFound("Display"));
        String mode = c.displayNameModeOrDefault();
        List<DisplayDoctor> doctors = queue.all(c.getId()).stream().map(q -> doctor(q, mode)).toList();
        return new DisplayView(c.displayName(), mode, c.replyLanguageList(), doctors, LocalDateTime.now());
    }

    private DisplayDoctor doctor(QueueView q, String mode) {
        QueueEntry cur = q.current();
        List<DisplayPatient> next = q.waiting().stream().limit(NEXT_SHOWN).map(e -> patient(e, mode)).toList();
        return new DisplayDoctor(q.doctorId(), q.doctorName(), cur == null ? null : patient(cur, mode),
                q.lastCalledAt(), next, q.waiting().size());
    }

    private DisplayPatient patient(QueueEntry e, String mode) {
        return new DisplayPatient(e.tokenNumber(), displayName(e.patientName(), mode), e.emergency());
    }

    /** FULL → "Ramesh Kumar", SHORT → "Ramesh K.", TOKEN → null. */
    static String displayName(String name, String mode) {
        // A name that's really a phone number never goes on the waiting-room screen
        if (name == null || name.isBlank() || "TOKEN".equals(mode) || com.siletry.common.Phone.looksLikePhone(name)) return null;
        String clean = name.trim().replaceAll("\\s+", " ");
        if ("FULL".equals(mode)) return clean;
        String[] parts = clean.split(" ");
        if (parts.length == 1) return parts[0];
        String last = parts[parts.length - 1];
        return parts[0] + " " + Character.toUpperCase(last.charAt(0)) + ".";
    }

    public static String parseMode(String raw) {
        String m = raw.trim().toUpperCase(Locale.ROOT);
        if (!List.of("FULL", "SHORT", "TOKEN").contains(m))
            throw ApiException.badRequest("Display names must be FULL, SHORT or TOKEN");
        return m;
    }

    /** Settings screen: the display link, created the first time it's asked for. */
    @Transactional
    public DisplaySettings settings(Long clinicId) {
        Clinic c = clinics.findById(clinicId).orElseThrow(() -> ApiException.notFound("Clinic"));
        if (c.getDisplayCode() == null) c.setDisplayCode(newCode());
        return new DisplaySettings(c.getDisplayCode(), c.displayNameModeOrDefault());
    }

    /** New link; the old one stops working (e.g. someone shared it). */
    @Transactional
    public DisplaySettings rotate(Long clinicId) {
        Clinic c = clinics.findById(clinicId).orElseThrow(() -> ApiException.notFound("Clinic"));
        c.setDisplayCode(newCode());
        return new DisplaySettings(c.getDisplayCode(), c.displayNameModeOrDefault());
    }

    private String newCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder(12);
            for (int i = 0; i < 12; i++) sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            String code = sb.toString();
            if (clinics.findByDisplayCode(code).isEmpty()) return code;
        }
        throw new IllegalStateException("Couldn't generate a display code");
    }
}
