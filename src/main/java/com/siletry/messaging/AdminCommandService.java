package com.siletry.messaging;

import com.siletry.appointment.Appointment;
import com.siletry.appointment.AppointmentRepository;
import com.siletry.appointment.BookedBy;
import com.siletry.appointment.BookingService;
import com.siletry.appointment.SlotService;
import com.siletry.patient.PatientRepository;
import com.siletry.patient.Patient;
import com.siletry.patient.PatientService;
import com.siletry.appointment.AppointmentStatus;
import com.siletry.auth.AppUser;
import com.siletry.auth.AppUserRepository;
import com.siletry.common.Phone;
import com.siletry.doctor.Doctor;
import com.siletry.doctor.DoctorRepository;
import com.siletry.queue.QueueDtos.QueueView;
import com.siletry.queue.QueueService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Doctors and receptionists talk to the central Siletry number.
 * "next" → Call next, "queue" → who's waiting, "today" → today's count.
 */
@Service
public class AdminCommandService {

    private final AppUserRepository users;
    private final DoctorRepository doctors;
    private final QueueService queue;
    private final AppointmentRepository appointments;
    private final OutboundMessageService outbound;
    private final com.siletry.clinic.ClinicRepository clinics;
    private final PatientService patients;
    private final PatientRepository patientRepo;
    private final BookingService booking;
    private final SlotService slots;
    private final NotificationService notify;

    public AdminCommandService(AppUserRepository users, DoctorRepository doctors, QueueService queue,
                               AppointmentRepository appointments, OutboundMessageService outbound,
                               com.siletry.clinic.ClinicRepository clinics, PatientService patients,
                               PatientRepository patientRepo, BookingService booking, SlotService slots,
                               NotificationService notify) {
        this.clinics = clinics;
        this.patients = patients;
        this.patientRepo = patientRepo;
        this.booking = booking;
        this.slots = slots;
        this.notify = notify;
        this.users = users;
        this.doctors = doctors;
        this.queue = queue;
        this.appointments = appointments;
        this.outbound = outbound;
    }

    private record Sender(Long clinicId, Doctor doctor) {}

    @Transactional
    public String handle(String rawPhone, String text) {
        String phone = Phone.normalize(rawPhone);
        Optional<Sender> sender = identify(phone);
        if (sender.isEmpty()) {
            return send(phone, "This number isn't linked to a Siletry clinic. Add it as a doctor's alert mobile or a staff phone in Siletry.", null);
        }
        Long clinicId = sender.get().clinicId();
        String lower = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        List<Doctor> active = doctors.findByClinicIdAndActiveTrueOrderByNameAsc(clinicId);

        if (lower.startsWith("next") || lower.equals(MessageTexts.BTN_CALL_NEXT.toLowerCase(Locale.ROOT))) {
            Doctor d = sender.get().doctor();
            String rest = lower.replaceFirst("^(call\\s+)?next", "").trim();
            if (!rest.isEmpty()) {
                d = active.stream().filter(x -> x.getName().toLowerCase(Locale.ROOT).contains(rest)
                        || x.shortName().toLowerCase(Locale.ROOT).contains(rest)).findFirst().orElse(d);
            }
            if (d == null && active.size() == 1) d = active.get(0);
            if (d == null) {
                List<String> buttons = active.stream().limit(3).map(x -> "Next " + x.shortName()).toList();
                return send(phone, "Which doctor's queue?", buttons);
            }
            QueueView q = queue.callNext(clinicId, d.getId());
            if (q.current() == null) return send(phone, "Nobody is waiting for " + d.displayName() + " right now.", null);
            String after = q.waiting().isEmpty() ? "No one else is waiting."
                    : q.waiting().size() + " waiting. Next up: token #" + q.waiting().get(0).tokenNumber() + ".";
            return send(phone, "Called token #" + q.current().tokenNumber() + " (" + q.current().patientName() + "). " + after,
                    List.of(MessageTexts.BTN_CALL_NEXT));
        }

        // "ADD Ramesh Kumar 9876543210 [dr sharma] [emergency]" → walk-in token
        Matcher add = ADD_CMD.matcher(text == null ? "" : text.trim());
        if (add.matches()) {
            return addWalkIn(phone, clinicId, sender.get(), active, add.group(1));
        }

        // "BOOK Ramesh 9876543210 5pm [dr sharma] [tomorrow]" → phone booking for a time slot
        Matcher book = BOOK_CMD.matcher(text == null ? "" : text.trim());
        if (book.matches()) {
            return phoneBooking(phone, clinicId, sender.get(), active, book.group(1));
        }

        // "IN 9876543210" or "IN Ramesh" → patient with a booking has arrived, give them a token
        Matcher in = IN_CMD.matcher(text == null ? "" : text.trim());
        if (in.matches()) {
            return arrived(phone, clinicId, in.group(1).trim());
        }

        java.util.regex.Matcher late = java.util.regex.Pattern
                .compile("(?:running\\s+)?(?:late\\s+(?:by\\s+)?(\\d{1,3})|(\\d{1,3})\\s*(?:m|min|mins|minutes)?\\s+late)")
                .matcher(lower);
        if (late.find()) {
            int minutes = Integer.parseInt(late.group(1) != null ? late.group(1) : late.group(2));
            com.siletry.clinic.Clinic clinic = clinics.findById(clinicId).orElseThrow();
            if (!clinic.delayAnnouncementsOn()) {
                return send(phone, "Delay announcements are switched off. Turn them on in Siletry → Automations.", null);
            }
            Doctor d = sender.get().doctor();
            if (d == null && active.size() == 1) d = active.get(0);
            if (d == null) return send(phone, "Which doctor is late? Send it from the doctor's own phone, or use Announce delay in Siletry.", null);
            int n = queue.announceDelay(clinicId, d.getId(), Math.max(5, Math.min(minutes, 240)), null).patientsNotified();
            return send(phone, "Done. Told " + n + " patient" + (n == 1 ? "" : "s") + " that " + d.displayName() + " is running about " + minutes + " minutes late.", null);
        }

        if (lower.startsWith("queue") || lower.equals("status")) {
            StringBuilder sb = new StringBuilder();
            for (Doctor d : active) {
                QueueView q = queue.view(clinicId, d.getId());
                sb.append(d.displayName()).append(": ")
                        .append(q.current() == null ? "nobody in" : "with #" + q.current().tokenNumber())
                        .append(", ").append(q.waiting().size()).append(" waiting\n");
            }
            return send(phone, sb.length() == 0 ? "No doctors set up yet." : sb.toString().trim(), List.of(MessageTexts.BTN_CALL_NEXT));
        }

        if (lower.startsWith("today")) {
            LocalDateTime ds = LocalDate.now().atStartOfDay();
            long count = appointments.findInRange(clinicId, ds, ds.plusDays(1)).stream()
                    .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED).count();
            return send(phone, count + " appointments today.", null);
        }

        return send(phone, "Commands: ADD Ramesh 9876543210 (walk-in token), BOOK Ramesh 9876543210 5pm (phone booking), IN 9876543210 (booked patient arrived), NEXT (call the next patient), QUEUE (who's waiting), TODAY (today's count), LATE 30 (tell today's patients you're 30 minutes late).",
                List.of(MessageTexts.BTN_CALL_NEXT));
    }

    private static final Pattern ADD_CMD = Pattern.compile("^(?:add|new|walk\\s*-?\\s*in)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern MOBILE = Pattern.compile("(?:\\+?91[\\s-]?)?([6-9]\\d{4}[\\s-]?\\d{5})");
    private static final Pattern URGENT = Pattern.compile("(?i)\\b(emergency|urgent)\\b");
    private static final Pattern DOCTOR_SUFFIX = Pattern.compile("(?i)\\s*\\b(?:dr\\.?|doctor)\\s+(.+)$");

    /** Receptionist adds a walk-in from WhatsApp. Name + mobile, doctor optional. */
    private String addWalkIn(String phone, Long clinicId, Sender sender, List<Doctor> active, String args) {
        Matcher m = MOBILE.matcher(args);
        if (!m.find()) {
            return send(phone, "Send it like this: ADD Ramesh Kumar 9876543210", null);
        }
        String mobile = m.group(1).replaceAll("[\\s-]", "");
        String rest = (args.substring(0, m.start()) + " " + args.substring(m.end())).trim();

        boolean emergency = URGENT.matcher(rest).find();
        rest = URGENT.matcher(rest).replaceAll(" ").replaceAll("\\s+", " ").trim();

        Doctor d = sender.doctor();
        String name = rest;
        Matcher dm = DOCTOR_SUFFIX.matcher(rest);
        if (dm.find()) {
            String q = dm.group(1).trim().toLowerCase(Locale.ROOT);
            name = rest.substring(0, dm.start()).trim();
            d = active.stream().filter(x -> x.getName().toLowerCase(Locale.ROOT).contains(q)
                    || x.shortName().toLowerCase(Locale.ROOT).contains(q)).findFirst().orElse(null);
            if (d == null) return send(phone, "Couldn't find a doctor called \"" + q + "\".", null);
        }
        if (name.isBlank()) {
            return send(phone, "Patient's name is missing. Send it like this: ADD Ramesh Kumar " + mobile, null);
        }
        if (d == null && active.size() == 1) d = active.get(0);
        if (d == null) {
            if (active.isEmpty()) return send(phone, "No doctors set up yet.", null);
            return send(phone, "Which doctor? Add it at the end, like: ADD " + name + " " + mobile + " dr "
                    + active.get(0).shortName(), null);
        }

        Patient p = patients.findOrCreate(clinicId, mobile, name, true);
        // Family phone: same number, different person. Keep the record, call out the right name.
        String visitor = com.siletry.queue.QueueController.sameName(p.getName(), name) ? null : name;
        Appointment a = queue.walkIn(clinicId, p.getId(), d.getId(), null, emergency, BookedBy.WALK_IN,
                "whatsapp-desk", null, visitor);
        int ahead = queue.view(clinicId, d.getId()).waiting().stream()
                .filter(e -> e.appointmentId().equals(a.getId())).findFirst()
                .map(e -> e.position() - 1).orElse(0);
        return send(phone, "✅ Token #" + a.getTokenNumber() + " – " + a.nameFor(p.getName()) + " for " + d.displayName() + ". "
                + (ahead == 0 ? "Next in line." : ahead + " ahead."), List.of(MessageTexts.BTN_CALL_NEXT));
    }

    private static final Pattern BOOK_CMD = Pattern.compile("^(?:book|phone)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern IN_CMD = Pattern.compile("^(?:in|arrived|aa\\s*gaye?|aaya|aayi)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TOMORROW = Pattern.compile("(?i)\\b(tomorrow|tmrw|kal)\\b");
    private static final Pattern TIME = Pattern.compile("(?i)(?:\\bat\\s+)?\\b(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm|baje)?\\b");
    private static final java.time.format.DateTimeFormatter TIME_FMT =
            java.time.format.DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    /** Patient called the clinic. Books a real slot; they get a token when they arrive (IN command). */
    private String phoneBooking(String phone, Long clinicId, Sender sender, List<Doctor> active, String args) {
        Matcher m = MOBILE.matcher(args);
        if (!m.find()) {
            return send(phone, "Send it like this: BOOK Ramesh Kumar 9876543210 5pm", null);
        }
        String mobile = m.group(1).replaceAll("[\\s-]", "");
        String rest = (args.substring(0, m.start()) + " " + args.substring(m.end())).trim();

        boolean tomorrow = TOMORROW.matcher(rest).find();
        rest = TOMORROW.matcher(rest).replaceAll(" ");

        LocalTime time = null;
        Matcher tm = TIME.matcher(rest);
        if (tm.find()) {
            int h = Integer.parseInt(tm.group(1));
            int min = tm.group(2) == null ? 0 : Integer.parseInt(tm.group(2));
            String ampm = tm.group(3) == null ? "" : tm.group(3).toLowerCase(Locale.ROOT);
            if (ampm.equals("pm") && h < 12) h += 12;
            else if (ampm.equals("am") && h == 12) h = 0;
            else if (!ampm.equals("am") && !ampm.equals("pm") && h >= 1 && h <= 7) h += 12; // "5 baje" = 5 PM at a clinic
            if (h > 23 || min > 59) return send(phone, "That time doesn't look right. Try: BOOK Ramesh 9876543210 5:30pm", null);
            time = LocalTime.of(h, min);
            rest = rest.substring(0, tm.start()) + " " + rest.substring(tm.end());
        }
        rest = rest.replaceAll("\\s+", " ").trim();

        Doctor d = sender.doctor();
        String name = rest;
        Matcher dm = DOCTOR_SUFFIX.matcher(rest);
        if (dm.find()) {
            String q = dm.group(1).trim().toLowerCase(Locale.ROOT);
            name = rest.substring(0, dm.start()).trim();
            d = active.stream().filter(x -> x.getName().toLowerCase(Locale.ROOT).contains(q)
                    || x.shortName().toLowerCase(Locale.ROOT).contains(q)).findFirst().orElse(null);
            if (d == null) return send(phone, "Couldn't find a doctor called \"" + q + "\".", null);
        }
        if (name.isBlank()) {
            return send(phone, "Patient's name is missing. Send it like this: BOOK Ramesh Kumar " + mobile + " 5pm", null);
        }
        if (d == null && active.size() == 1) d = active.get(0);
        if (d == null) {
            if (active.isEmpty()) return send(phone, "No doctors set up yet.", null);
            return send(phone, "Which doctor? Add it at the end, like: BOOK " + name + " " + mobile + " 5pm dr "
                    + active.get(0).shortName(), null);
        }

        LocalDate day = LocalDate.now().plusDays(tomorrow ? 1 : 0);
        LocalDateTime start;
        if (time != null) {
            start = day.atTime(time);
            if (start.isBefore(LocalDateTime.now().minusMinutes(5))) {
                return send(phone, "That time has already passed today. Add TOMORROW to book for tomorrow.", null);
            }
        } else {
            LocalDateTime now = LocalDateTime.now();
            List<LocalDateTime> free = slots.freeSlots(d, day, false).stream().filter(t -> t.isAfter(now)).toList();
            if (free.isEmpty() && !tomorrow) {
                day = day.plusDays(1);
                free = slots.freeSlots(d, day, false);
            }
            if (free.isEmpty()) return send(phone, d.displayName() + " has no free slots. Add a time, like: BOOK " + name + " " + mobile + " 6pm", null);
            start = free.get(0);
        }

        Patient p = patients.findOrCreate(clinicId, mobile, name, true);
        Appointment a;
        try {
            a = booking.book(new BookingService.BookCommand(clinicId, p.getId(), d.getId(), start, null, "Phone booking",
                    null, BookedBy.FRONT_DESK, "phone", true, null, null, null), false);
        } catch (com.siletry.common.ApiException e) {
            List<LocalDateTime> free = slots.freeSlots(d, start.toLocalDate(), false).stream()
                    .filter(t -> !t.isBefore(LocalDateTime.now())).limit(3).toList();
            String alt = free.isEmpty() ? "" : " Free: " + String.join(", ", free.stream().map(t -> t.format(TIME_FMT)).toList()) + ".";
            return send(phone, "Couldn't book " + start.format(TIME_FMT) + ": " + e.getMessage() + "." + alt, null);
        }
        notify.bookingConfirmed(a);
        String when = (a.getStartAt().toLocalDate().equals(LocalDate.now()) ? "today" : "tomorrow") + " at "
                + a.getStartAt().format(TIME_FMT);
        return send(phone, "📞 Booked " + p.getName() + " with " + d.displayName() + " " + when
                + ". When they arrive, send: IN " + mobile, null);
    }

    /** Booked patient walked in. Find today's booking by mobile or name and check them in. */
    private String arrived(String phone, Long clinicId, String who) {
        LocalDateTime ds = LocalDate.now().atStartOfDay();
        List<Appointment> todays = appointments.findInRange(clinicId, ds, ds.plusDays(1)).stream()
                .filter(a -> a.getStatus() == AppointmentStatus.CONFIRMED).toList();
        if (todays.isEmpty()) return send(phone, "No pending bookings today. For a new patient send: ADD name mobile", null);

        java.util.Map<Long, Patient> pmap = patientRepo.findAllById(todays.stream().map(Appointment::getPatientId).toList())
                .stream().collect(java.util.stream.Collectors.toMap(Patient::getId, x -> x));

        Matcher m = MOBILE.matcher(who);
        List<Appointment> hits;
        if (m.find()) {
            String mobile = Phone.normalize(m.group(1).replaceAll("[\\s-]", ""));
            hits = todays.stream().filter(a -> pmap.get(a.getPatientId()) != null
                    && mobile != null && mobile.equals(pmap.get(a.getPatientId()).getPhone())).toList();
        } else {
            String q = who.toLowerCase(Locale.ROOT);
            hits = todays.stream().filter(a -> pmap.get(a.getPatientId()) != null
                    && pmap.get(a.getPatientId()).getName() != null
                    && pmap.get(a.getPatientId()).getName().toLowerCase(Locale.ROOT).contains(q)).toList();
        }
        if (hits.isEmpty()) return send(phone, "No booking today for \"" + who + "\". For a walk-in send: ADD name mobile", null);
        if (hits.size() > 1) {
            StringBuilder sb = new StringBuilder("More than one booking matches. Send IN with the mobile number:\n");
            hits.stream().limit(5).forEach(a -> {
                Patient p = pmap.get(a.getPatientId());
                sb.append("• ").append(p.getName()).append(" – ").append(Phone.pretty(p.getPhone()))
                        .append(" (").append(a.getStartAt().format(TIME_FMT)).append(")\n");
            });
            return send(phone, sb.toString().trim(), null);
        }
        Appointment a = queue.checkIn(clinicId, hits.get(0).getId());
        Patient p = pmap.get(a.getPatientId());
        int ahead = queue.view(clinicId, a.getDoctorId()).waiting().stream()
                .filter(e -> e.appointmentId().equals(a.getId())).findFirst()
                .map(e -> e.position() - 1).orElse(0);
        return send(phone, "✅ " + p.getName() + " checked in. Token #" + a.getTokenNumber() + ". "
                + (ahead == 0 ? "Next in line." : ahead + " ahead."), List.of(MessageTexts.BTN_CALL_NEXT));
    }

    private Optional<Sender> identify(String phone) {
        if (phone == null) return Optional.empty();
        List<Doctor> ds = doctors.findByAlertMobileAndActiveTrue(phone);
        if (!ds.isEmpty()) return Optional.of(new Sender(ds.get(0).getClinicId(), ds.get(0)));
        List<AppUser> us = users.findByPhoneAndActiveTrue(phone);
        if (!us.isEmpty()) {
            AppUser u = us.get(0);
            Doctor d = u.getDoctorId() == null ? null : doctors.findById(u.getDoctorId()).orElse(null);
            return Optional.of(new Sender(u.getClinicId(), d));
        }
        return Optional.empty();
    }

    private String send(String phone, String body, List<String> buttons) {
        outbound.sendAdmin(phone, body, buttons);
        return body;
    }
}
