package com.siletry.messaging;

import com.siletry.clinic.Clinic;
import com.siletry.common.Language;
import com.siletry.patient.Patient;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class HindiSupportTest {

    @Test
    void detectsRomanAndDevanagariHindi() {
        assertThat(Language.detect("doctor ko dikhana hai")).isEqualTo("hi");
        assertThat(Language.detect("kal subah aa sakte hain?")).isEqualTo("hi");
        assertThat(Language.detect("मुझे अपॉइंटमेंट चाहिए")).isEqualTo("hi");
        assertThat(Language.detect("haan ji")).isEqualTo("hi");
        assertThat(Language.detect("I want to book an appointment for tomorrow")).isEqualTo("en");
        assertThat(Language.detect("hi")).isEqualTo("en");
        assertThat(Language.detect("ok ji")).isEqualTo("en");
        // Button replies carry no language signal
        assertThat(Language.detect("10:30 am")).isNull();
        assertThat(Language.detect("Wed 23 Sep")).isNull();
    }

    @Test
    void picksReplyLanguageFromClinicAndChat() {
        Clinic both = new Clinic();
        both.setReplyLanguages("en,hi");
        Conversation conv = new Conversation();
        conv.setLanguage("hi");
        assertThat(MessageTexts.lang(both, new Patient(), conv)).isEqualTo("hi");
        conv.setLanguage("en");
        assertThat(MessageTexts.lang(both, new Patient(), conv)).isEqualTo("en");

        Clinic englishOnly = new Clinic();
        englishOnly.setReplyLanguages("en");
        conv.setLanguage("hi");
        assertThat(MessageTexts.lang(englishOnly, new Patient(), conv)).isEqualTo("en");

        Clinic hindiFirst = new Clinic();
        hindiFirst.setReplyLanguages("hi,en");
        assertThat(MessageTexts.lang(hindiFirst, new Patient(), null)).isEqualTo("hi");
        assertThat(MessageTexts.lang(both, new Patient(), null)).isEqualTo("en");
    }

    @Test
    void hindiButtonsAreRecognisedAndFitWhatsApp() {
        for (String b : new String[] { MessageTexts.BTN_BOOK, MessageTexts.BTN_CHECK_IN, MessageTexts.BTN_TALK,
                MessageTexts.BTN_ANOTHER_DAY, MessageTexts.BTN_YES_CANCEL, MessageTexts.BTN_KEEP }) {
            String hi = MessageTexts.btn("hi", b);
            assertThat(hi.length()).as(hi).isLessThanOrEqualTo(20);
            assertThat(MessageTexts.isButton(hi, b)).isTrue();
            assertThat(MessageTexts.isButton(b, b)).isTrue();
        }
    }

    @Test
    void yesInEnglishAndHindi() {
        assertThat(BotService.isYes("yes")).isTrue();
        assertThat(BotService.isYes("yes!")).isTrue();
        assertThat(BotService.isYes("haan ji")).isTrue();
        assertThat(BotService.isYes("ठीक है")).isTrue();
        assertThat(BotService.isYes("yes but can i come later")).isFalse();
    }

    @Test
    void typedDayNamePicksTheOfferedDate() {
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        LocalDate tuesday = monday.plusDays(1);
        Map<String, String> options = new LinkedHashMap<>();
        options.put("Mon", monday.toString());
        options.put("Tue", tuesday.toString());
        assertThat(BotService.weekdayIn("monday please", options)).isEqualTo(monday);
        assertThat(BotService.weekdayIn("mangalvar ko", options)).isEqualTo(tuesday);
        assertThat(BotService.weekdayIn("सोमवार", options)).isEqualTo(monday);
        assertThat(BotService.weekdayIn("money", options)).isNull();
    }

    @Test
    void hindiEmergenciesAreCaught() {
        assertThat(EmergencyDetector.detect("seene me dard ho raha hai")).contains(EmergencyDetector.Kind.MEDICAL);
        assertThat(EmergencyDetector.detect("papa behosh ho gaye")).contains(EmergencyDetector.Kind.MEDICAL);
        assertThat(EmergencyDetector.detect("saanp ne kaata")).contains(EmergencyDetector.Kind.MEDICAL);
        assertThat(EmergencyDetector.detect("doctor ko dikhana hai")).isEqualTo(Optional.empty());
    }
}
