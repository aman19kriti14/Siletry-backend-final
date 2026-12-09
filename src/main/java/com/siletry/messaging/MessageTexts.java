package com.siletry.messaging;

import com.siletry.clinic.Clinic;
import com.siletry.common.Fmt;
import com.siletry.common.Language;
import com.siletry.doctor.Doctor;
import com.siletry.patient.Patient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Everything the bot says, in one place. English and Hindi.
 *
 * Each message has an English-only form (kept for older callers and tests) and a
 * form that takes the reply language ("en" or "hi"). {@link #lang} picks the
 * language for a patient: Hindi only when the clinic has Hindi switched on in
 * Setup and the patient writes in Hindi (Devanagari or Roman Hindi like
 * "doctor ko dikhana hai").
 */
public final class MessageTexts {

	private MessageTexts() {
	}

	public static final String BTN_BOOK = "Book appointment";
	public static final String BTN_CHECK_IN = "I'm at the clinic";
	public static final String BTN_TALK = "Talk to clinic";
	public static final String BTN_ANOTHER_DAY = "Another day";
	public static final String BTN_YES = "YES";
	public static final String BTN_CHANGE = "CHANGE";
	public static final String BTN_CANCEL = "CANCEL";
	public static final String BTN_YES_CANCEL = "Yes, cancel";
	public static final String BTN_KEEP = "Keep it";
	public static final String BTN_CALL_NEXT = "Call next";

	/** Hindi button labels (WhatsApp allows 20 characters). Keyed by the English label. */
	private static final Map<String, String> BTN_HI = Map.of(
			BTN_BOOK, "अपॉइंटमेंट लें",
			BTN_CHECK_IN, "मैं क्लिनिक पर हूँ",
			BTN_TALK, "क्लिनिक से बात करें",
			BTN_ANOTHER_DAY, "दूसरा दिन",
			BTN_YES_CANCEL, "हाँ, रद्द करें",
			BTN_KEEP, "रहने दें");

	// =====================================================================
	// Language
	// =====================================================================

	/**
	 * Reply language for this patient: "hi" when the clinic replies in Hindi and
	 * the patient's latest message (or, failing that, their saved preference) is
	 * Hindi. A clinic that turned on Hindi but not English always gets Hindi. With
	 * nothing to go on, the clinic's first reply language wins.
	 */
	public static String lang(Clinic clinic, Patient patient, Conversation conv) {
		List<String> langs = clinic == null ? List.of("en") : clinic.replyLanguageList();
		if (!langs.contains(Language.HINDI))
			return Language.ENGLISH;
		if (!langs.contains(Language.ENGLISH))
			return Language.HINDI;
		String latest = conv == null ? null : conv.getLanguage();
		if (latest != null)
			return Language.HINDI.equals(latest) ? Language.HINDI : Language.ENGLISH;
		String pref = patient == null ? null : patient.getPreferredLanguage();
		if (pref != null && (Language.HINDI.equals(pref) || Language.ENGLISH.equals(pref)))
			return pref;
		// Never chatted (e.g. a walk-in added at the desk): the clinic's first language
		return langs.indexOf(Language.HINDI) < langs.indexOf(Language.ENGLISH) ? Language.HINDI : Language.ENGLISH;
	}

	static boolean hi(String lang) {
		return Language.HINDI.equals(lang);
	}

	/** Button label in the reply language. */
	public static String btn(String lang, String englishLabel) {
		return hi(lang) ? BTN_HI.getOrDefault(englishLabel, englishLabel) : englishLabel;
	}

	/** True if the patient tapped (or typed) this button, in English or Hindi. */
	public static boolean isButton(String text, String englishLabel) {
		if (text == null)
			return false;
		String t = text.trim();
		if (t.equalsIgnoreCase(englishLabel))
			return true;
		String h = BTN_HI.get(englishLabel);
		return h != null && t.equals(h);
	}

	/** "आज, 5:30 pm" / "कल, 5:30 pm" / "Wed 23 Sep, 5:30 pm" */
	static String whenHi(LocalDateTime t) {
		return dayHi(t.toLocalDate()) + ", " + Fmt.time(t);
	}

	public static String dayHi(LocalDate d) {
		LocalDate today = LocalDate.now();
		if (d.equals(today))
			return "आज";
		if (d.equals(today.plusDays(1)))
			return "कल";
		return Fmt.day(d);
	}

	/** Day label in the reply language ("Today"/"आज"). */
	public static String relativeDay(String lang, LocalDate d) {
		return hi(lang) ? dayHi(d) : Fmt.relativeDay(d);
	}

	// =====================================================================
	// Messages: English-only forms (unchanged wording)
	// =====================================================================

	public static String greeting(Clinic c) {
		return greeting("en", c);
	}

	public static String emergency() {
		return emergency("en");
	}

	public static String crisis() {
		return crisis("en");
	}

	public static String handedOff() {
		return handedOff("en");
	}

	public static String pickDoctor() {
		return pickDoctor("en");
	}

	public static String pickDay(Doctor d) {
		return pickDay("en", d);
	}

	public static String noDays(Doctor d) {
		return noDays("en", d);
	}

	public static String offerSlots(Doctor d, String dayLabel, String t1, String t2, String until) {
		return offerSlots("en", d, dayLabel, t1, t2, until);
	}

	public static String noSlotsThatDay(Doctor d, String dayLabel) {
		return noSlotsThatDay("en", d, dayLabel);
	}

	public static String booked(Clinic c, Doctor d, LocalDateTime start) {
		return booked("en", c, d, start);
	}

	public static String askReason() {
		return askReason("en");
	}

	public static String reasonNoted() {
		return reasonNoted("en");
	}

	public static String slotTaken() {
		return slotTaken("en");
	}

	public static String rescheduled(Clinic c, Doctor d, LocalDateTime start) {
		return rescheduled("en", c, d, start);
	}

	public static String confirmCancel(Doctor d, LocalDateTime start) {
		return confirmCancel("en", d, start);
	}

	public static String cancelled(Doctor d, LocalDateTime start) {
		return cancelled("en", d, start);
	}

	public static String keptAppointment() {
		return keptAppointment("en");
	}

	public static String noUpcoming() {
		return noUpcoming("en");
	}

	public static String reminder(Clinic c, Doctor d, LocalDateTime start) {
		return reminder("en", c, d, start);
	}

	public static String reminderConfirmed() {
		return reminderConfirmed("en");
	}

	public static String checkedIn(int token, int ahead, int etaMinutes) {
		return checkedIn("en", token, ahead, etaMinutes);
	}

	public static String comeIn(int token, Doctor d) {
		return comeIn("en", token, d);
	}

	public static String almostTurn(int token) {
		return almostTurn("en", token);
	}

	public static String missedCall(int token, boolean someoneElseIn) {
		return missedCall("en", token, someoneElseIn);
	}

	public static String delay(Doctor d, int minutes, String note) {
		return delay("en", d, minutes, note);
	}

	public static String noDoctorNow() {
		return noDoctorNow("en");
	}

	public static String followUpDue(Doctor d, String title, String t1, String t2) {
		return followUpDue("en", d, title, t1, t2);
	}

	public static String optedOut() {
		return optedOut("en");
	}

	public static String reviewRequest(Clinic c) {
		return "Thanks for visiting " + c.getName() + ". If you have a minute, a Google review helps us a lot: "
				+ c.getGoogleReviewLink();
	}

	public static String clinicCancelled(Doctor d, LocalDateTime start, String reason) {
		return clinicCancelled("en", d, start, reason);
	}

	// =====================================================================
	// Messages in the reply language
	// =====================================================================

	public static String greeting(String lang, Clinic c) {
		if (hi(lang))
			return "नमस्ते! यह " + c.getName()
					+ " है। मैं आपकी अपॉइंटमेंट बुक कर सकता हूँ, या आप क्लिनिक पर हैं तो आपका टोकन बना सकता हूँ। आप क्या करना चाहेंगे?";
		return "Hi! This is " + c.getName()
				+ ". I can book an appointment for you or check you in if you're at the clinic. What would you like to do?";
	}

	public static String emergency(String lang) {
		if (hi(lang))
			return "यह इमरजेंसी लग रही है। अभी 108 पर एम्बुलेंस के लिए कॉल करें या सबसे पास के इमरजेंसी अस्पताल जाएँ। "
					+ "यहाँ जवाब का इंतज़ार न करें। मैंने क्लिनिक की टीम को भी बता दिया है।";
		return "This sounds like it could be an emergency. Please call 108 for an ambulance or go to the nearest emergency room right now. "
				+ "Don't wait for a reply here. I've also alerted the clinic team.";
	}

	public static String crisis(String lang) {
		if (hi(lang))
			return "मुझे बहुत दुख है कि आप इससे गुज़र रहे हैं। आप अकेले नहीं हैं। कृपया Tele-MANAS को 14416 पर कॉल करें "
					+ "(मुफ़्त, 24 घंटे), या तुरंत खतरा हो तो 112 पर। मैंने क्लिनिक की टीम को बता दिया है ताकि कोई आपसे संपर्क करे।";
		return "I'm really sorry you're going through this. You don't have to face it alone. Please call Tele-MANAS on 14416 "
				+ "(free, 24x7) or 112 if you're in immediate danger. I've let the clinic team know so someone can reach out.";
	}

	public static String handedOff(String lang) {
		if (hi(lang))
			return "धन्यवाद। मैंने आपका संदेश क्लिनिक की टीम को भेज दिया है, वे जल्द ही यहीं जवाब देंगे।";
		return "Thanks. I've passed this to the clinic team and they'll reply here soon.";
	}

	public static String pickDoctor(String lang) {
		return hi(lang) ? "आप किस डॉक्टर को दिखाना चाहते हैं?" : "Which doctor would you like to see?";
	}

	public static String pickDoctorCheckIn(String lang) {
		return hi(lang) ? "स्वागत है! आप किस डॉक्टर को दिखाने आए हैं?" : "Welcome! Which doctor are you here to see?";
	}

	public static String pickDay(String lang, Doctor d) {
		return hi(lang) ? d.displayName() + " को किस दिन दिखाना चाहेंगे?"
				: "When would you like to see " + d.displayName() + "?";
	}

	public static String noDays(String lang, Doctor d) {
		if (hi(lang))
			return "माफ़ कीजिए, अगले कुछ दिनों में " + d.displayName()
					+ " के पास कोई खाली समय नहीं है। मैंने क्लिनिक की टीम से आपकी मदद करने को कहा है।";
		return "Sorry, " + d.displayName()
				+ " has no free slots in the next few days. I've asked the clinic team to help you.";
	}

	public static String offerSlots(String lang, Doctor d, String dayLabel, String t1, String t2, String until) {
		if (hi(lang)) {
			String lead = until == null ? "" : d.displayName() + " आज " + until + " तक मरीज़ देख रहे हैं। ";
			if (t2 == null)
				return lead + dayLabel + " " + t1 + " खाली है। बुक कर दूँ?";
			return lead + dayLabel + " " + t1 + " और " + t2 + " खाली हैं। कौन-सा समय ठीक रहेगा?";
		}
		String day = dayLabel.equalsIgnoreCase("Today") || dayLabel.equalsIgnoreCase("Tomorrow")
				? dayLabel.toLowerCase()
				: "on " + dayLabel;
		String lead = until == null ? "" : d.displayName() + " is seeing patients till " + until + ". ";
		if (t2 == null)
			return lead + t1 + " is free " + day + ". Shall I book it?";
		return lead + t1 + " and " + t2 + " are free " + day + ". Which works for you?";
	}

	public static String noSlotsThatDay(String lang, Doctor d, String dayLabel) {
		if (hi(lang))
			return dayLabel + " " + d.displayName() + " के पास कोई खाली समय नहीं है। कोई और दिन चुनें?";
		return d.displayName() + " has no free slots " + dayLabel.toLowerCase() + ". Pick another day?";
	}

	public static String booked(String lang, Clinic c, Doctor d, LocalDateTime start) {
		if (hi(lang))
			return "बुक हो गया। " + d.displayName() + " आपको " + whenHi(start) + " पर " + c.locationLine()
					+ " में देखेंगे। समय बदलने के लिए CHANGE और रद्द करने के लिए CANCEL लिखें।";
		return "Booked. " + d.displayName() + " will see you " + Fmt.when(start) + " at " + c.locationLine() + ". "
				+ "Reply CHANGE to reschedule or CANCEL to cancel.";
	}

	public static String askReason(String lang) {
		if (hi(lang))
			return "डॉक्टर को कुछ बताना है? दिखाने की वजह लिखें (जैसे: 3 दिन से बुखार)।";
		return "Anything the doctor should know? Reply with the reason for your visit (for example: fever for 3 days).";
	}

	public static String reasonNoted(String lang) {
		return hi(lang) ? "नोट कर लिया, धन्यवाद। जल्द मिलते हैं।" : "Noted, thank you. See you soon.";
	}

	public static String slotTaken(String lang) {
		return hi(lang) ? "माफ़ कीजिए, वह समय अभी-अभी किसी और ने ले लिया। ये अगले खाली समय हैं।"
				: "Sorry, that slot was just taken. Here are the next free ones.";
	}

	public static String rescheduled(String lang, Clinic c, Doctor d, LocalDateTime start) {
		if (hi(lang))
			return "हो गया, आपकी अपॉइंटमेंट बदल दी गई है। " + d.displayName() + " आपको " + whenHi(start) + " पर "
					+ c.locationLine() + " में देखेंगे।";
		return "Done, your appointment is moved. " + d.displayName() + " will see you " + Fmt.when(start) + " at "
				+ c.locationLine() + ".";
	}

	public static String confirmCancel(String lang, Doctor d, LocalDateTime start) {
		if (hi(lang))
			return d.displayName() + " के साथ " + whenHi(start) + " की अपॉइंटमेंट रद्द करें?";
		return "Cancel your appointment with " + d.displayName() + " " + Fmt.when(start) + "?";
	}

	public static String cancelled(String lang, Doctor d, LocalDateTime start) {
		if (hi(lang))
			return d.displayName() + " के साथ " + whenHi(start)
					+ " की आपकी अपॉइंटमेंट रद्द कर दी गई है। दोबारा बुक करने के लिए कभी भी मैसेज करें।";
		return "Your appointment with " + d.displayName() + " " + Fmt.when(start)
				+ " is cancelled. Message us anytime to book again.";
	}

	public static String keptAppointment(String lang) {
		return hi(lang) ? "ठीक है, आपकी अपॉइंटमेंट जैसी थी वैसी ही रहेगी।" : "Okay, your appointment stays as it is.";
	}

	public static String noUpcoming(String lang) {
		return hi(lang) ? "इस नंबर पर कोई आने वाली अपॉइंटमेंट नहीं मिली। क्या नई अपॉइंटमेंट बुक करें?"
				: "I couldn't find an upcoming appointment for this number. Would you like to book one?";
	}

	public static String reminder(String lang, Clinic c, Doctor d, LocalDateTime start) {
		if (hi(lang))
			return "याद दिला दें: " + whenHi(start) + " पर " + c.locationLine() + " में " + d.displayName()
					+ " के साथ आपकी अपॉइंटमेंट है। पक्का करने के लिए YES, समय बदलने के लिए CHANGE, रद्द करने के लिए CANCEL लिखें।";
		return "Reminder: you have an appointment with " + d.displayName() + " " + Fmt.when(start) + " at "
				+ c.locationLine() + ". " + "Reply YES to confirm, CHANGE to reschedule, or CANCEL to cancel.";
	}

	public static String reminderConfirmed(String lang) {
		return hi(lang) ? "पक्का करने के लिए धन्यवाद। तब मिलते हैं।" : "Thanks for confirming. See you then.";
	}

	public static String checkedIn(String lang, int token, int ahead, int etaMinutes) {
		if (hi(lang)) {
			if (ahead == 0)
				return "आपका नाम लिख लिया गया है। आपका टोकन नंबर " + token + " है। अगला नंबर आपका है, कृपया पास ही रहें।";
			return "आपका नाम लिख लिया गया है। आपका टोकन नंबर " + token + " है। आपसे पहले " + ahead
					+ " मरीज़ हैं, लगभग " + etaMinutes + " मिनट। आपकी बारी आने पर मैं मैसेज करूँगा।";
		}
		if (ahead == 0)
			return "You're checked in. Your token is #" + token + ". You're next, please stay close.";
		return "You're checked in. Your token is #" + token + ". " + ahead
				+ (ahead == 1 ? " patient is" : " patients are") + " ahead of you, about " + etaMinutes
				+ " minutes. I'll message you when it's your turn.";
	}

	public static String beingSeenNow(String lang) {
		return hi(lang) ? "आपकी बारी आ गई है। अगर अंदर नहीं गए हैं तो कृपया अभी जाएँ।"
				: "You're being seen now. Please go in if you haven't already.";
	}

	public static String comeIn(String lang, int token, Doctor d) {
		if (hi(lang))
			return "टोकन नंबर " + token + ": आपकी बारी आ गई है। कृपया अभी " + d.displayName() + " के पास जाएँ।";
		return "Token #" + token + ": it's your turn. Please go in to see " + d.displayName() + " now.";
	}

	public static String almostTurn(String lang, int token) {
		if (hi(lang))
			return "टोकन नंबर " + token + ": अभी वाले मरीज़ के बाद आपकी बारी है। कृपया डॉक्टर के कमरे के पास रहें।";
		return "Token #" + token + ": you're next after the current patient. Please be near the consultation room.";
	}

	public static String missedCall(String lang, int token, boolean someoneElseIn) {
		if (hi(lang))
			return "टोकन नंबर " + token + ": आपको बुलाया गया था पर आप नहीं मिले। "
					+ (someoneElseIn ? "अभी वाले मरीज़ के बाद आप अंदर जाएँगे। " : "") + "कृपया अभी रिसेप्शन पर आएँ।";
		return "Token #" + token + ": we called you but couldn't find you. "
				+ (someoneElseIn ? "You'll go in right after the current patient. " : "")
				+ "Please come to the front desk now.";
	}

	public static String delay(String lang, Doctor d, int minutes, String note) {
		String base = hi(lang)
				? "आज " + d.displayName() + " लगभग " + minutes + " मिनट देर से हैं। इंतज़ार के लिए माफ़ी।"
				: d.displayName() + " is running about " + minutes + " minutes late today. Sorry for the wait.";
		return note == null || note.isBlank() ? base : base + " " + note.trim();
	}

	public static String noDoctorNow(String lang) {
		return hi(lang) ? "अभी कोई डॉक्टर मरीज़ नहीं देख रहे हैं। क्या आप अपॉइंटमेंट बुक करना चाहेंगे?"
				: "No doctor is seeing patients right now. Would you like to book an appointment instead?";
	}

	public static String followUpDue(String lang, Doctor d, String title, String t1, String t2) {
		String slots = t2 == null ? t1 : t1 + (hi(lang) ? " या " : " or ") + t2;
		if (hi(lang)) {
			String who = d == null ? "डॉक्टर" : d.displayName();
			return who + " के साथ आपके " + title + " का समय हो गया है। मैं " + slots + " पर बुक कर सकता हूँ। कौन-सा ठीक रहेगा?";
		}
		String who = d == null ? "the doctor" : d.displayName();
		return "It's time for your " + title + " with " + who + ". I can book you in at " + slots + ". Which works?";
	}

	public static String optedOut(String lang) {
		return hi(lang) ? "ठीक है, अब आपको हमारी तरफ़ से रिमाइंडर नहीं आएँगे। क्लिनिक से बात करनी हो तो कभी भी मैसेज करें।"
				: "Okay, you won't get reminders from us anymore. Message us anytime if you need the clinic.";
	}

	public static String clinicCancelled(String lang, Doctor d, LocalDateTime start, String reason) {
		if (hi(lang)) {
			String base = d.displayName() + " के साथ " + whenHi(start) + " की आपकी अपॉइंटमेंट क्लिनिक ने रद्द कर दी है।";
			return (reason == null || reason.isBlank() ? base : base + " " + reason.trim())
					+ " दूसरा समय बुक करने के लिए यहीं जवाब दें।";
		}
		String base = "Your appointment with " + d.displayName() + " " + Fmt.when(start)
				+ " has been cancelled by the clinic.";
		return (reason == null || reason.isBlank() ? base : base + " " + reason.trim())
				+ " Reply here to book another time.";
	}

	public static String welcomeBack(String lang) {
		return hi(lang) ? "आपका स्वागत है! अपना ध्यान रखें।" : "You're welcome! Take care.";
	}

	public static String fees(String lang, String list) {
		return (hi(lang) ? "डॉक्टर की फीस: " : "Consultation fees: ") + list + ".";
	}

	public static String hoursHeader(String lang) {
		return hi(lang) ? "आज का समय:" : "Today's timings:";
	}

	public static String notInToday(String lang) {
		return hi(lang) ? "आज नहीं हैं" : "not in today";
	}

	public static String timeRange(String lang, String from, String to) {
		return from + (hi(lang) ? " से " : " to ") + to;
	}

	public static String address(String lang, String clinicName, String where) {
		if (hi(lang))
			return clinicName + " का पता: " + where + "। क्या आप अपॉइंटमेंट बुक करना चाहेंगे?";
		return clinicName + " is at " + where + ". Would you like to book a visit?";
	}

	static String lower(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT);
	}
}
