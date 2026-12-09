package com.siletry.common;

/**
 * Detects the script a patient writes in. Good enough for routing and stats.
 */
public final class Language {

    public static final String ENGLISH = "en";
    public static final String KANNADA = "kn";
    public static final String HINDI = "hi";
    public static final String TAMIL = "ta";
    public static final String TELUGU = "te";
    public static final String MALAYALAM = "ml";

    private Language() {}

    private static final java.util.regex.Pattern NO_SIGNAL = java.util.regex.Pattern.compile(
            "(?i)\\b(am|pm|mon|tue|wed|thu|fri|sat|sun|jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\\b|[0-9:.#,/-]");

    public static String detect(String text) {
        if (text == null || text.isBlank()) return null;
        // Button replies like "10:30 am" or "Wed 23 Sep" say nothing about the patient's language
        if (NO_SIGNAL.matcher(text).replaceAll("").isBlank()) return null;
        int kn = 0, hi = 0, ta = 0, te = 0, ml = 0, latin = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x0C80 && c <= 0x0CFF) kn++;
            else if (c >= 0x0900 && c <= 0x097F) hi++;
            else if (c >= 0x0B80 && c <= 0x0BFF) ta++;
            else if (c >= 0x0C00 && c <= 0x0C7F) te++;
            else if (c >= 0x0D00 && c <= 0x0D7F) ml++;
            else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) latin++;
        }
        int max = Math.max(Math.max(Math.max(kn, hi), Math.max(ta, te)), Math.max(ml, latin));
        if (max == 0) return null;
        if (max == kn) return KANNADA;
        if (max == hi) return HINDI;
        if (max == ta) return TAMIL;
        if (max == te) return TELUGU;
        if (max == ml) return MALAYALAM;
        return looksLikeRomanHindi(text) ? HINDI : ENGLISH;
    }

    /**
     * Hindi typed in English letters ("doctor ko dikhana hai", "kal subah aa sakte hain?").
     * Needs two common Hindi words, or one that never appears in English, so that
     * "hi" or "ok" alone doesn't switch anyone to Hindi.
     */
    private static final java.util.Set<String> HINGLISH_STRONG = java.util.Set.of(
            "hai", "hain", "hu", "hoon", "hun", "kya", "kyu", "kyun", "mujhe", "mujhko", "humko", "hume", "hamein",
            "chahiye", "chaiye", "nahi", "nahin", "nhi", "haan", "kab", "kaise", "kitna", "kitni", "kitne", "kahan",
            "kaha", "kidhar", "dikhana", "dikhane", "dikhna", "milna", "milega", "milegi", "sakte", "sakta", "sakti",
            "karna", "karni", "karo", "kijiye", "bataiye", "batao", "aaj", "subah", "shaam", "dopahar", "abhi",
            "gaya", "gayi", "gaye", "pahunch", "pahuch", "aaunga", "aaungi", "aayenge", "wala", "wali", "bhai",
            "ji", "aap", "apka", "aapka", "mera", "meri", "mere", "theek", "thik", "accha", "acha", "bukhar",
            "dard", "dawai", "dawa", "pet", "sir", "doctorji", "sahab", "sahib", "namaste", "pranam", "dhanyawad",
            "dhanyavad", "shukriya", "radd", "badalna", "badal", "naam", "likhwana", "lagana", "lagwana");
    private static final java.util.Set<String> HINGLISH_WEAK = java.util.Set.of("ko", "ka", "ki", "ke", "se", "me",
            "mein", "par", "pe", "aur", "ya", "to", "bhi", "kal", "ho", "na");
    private static final java.util.Set<String> NOT_ALONE = java.util.Set.of("ji", "sir", "pet", "aap");

    static boolean looksLikeRomanHindi(String text) {
        String[] words = text.toLowerCase(java.util.Locale.ROOT).split("[^a-z]+");
        int strong = 0, weak = 0;
        boolean strongAlone = false;
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (HINGLISH_STRONG.contains(w)) {
                strong++;
                if (!NOT_ALONE.contains(w)) strongAlone = true;
            } else if (HINGLISH_WEAK.contains(w)) {
                weak++;
            }
        }
        return (strongAlone && strong >= 1 && (strong + weak) >= 2) || strong >= 2
                || (strongAlone && words.length <= 2);
    }
}
