package com.siletry.common;

/**
 * Phone numbers are stored as digits with country code, no plus sign: 919845012345.
 */
public final class Phone {

    private Phone() {}

    public static String normalize(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        if (digits.length() == 10) return "91" + digits;
        if (digits.length() == 11 && digits.startsWith("0")) return "91" + digits.substring(1);
        return digits;
    }

    /**
     * Stands in for "no phone" on the one shared walk-in record per clinic. Never sent to,
     * never shown. Real numbers are digits only, so this can't collide with one.
     */
    public static final String NONE = "no-phone";

    public static boolean isNone(String normalized) {
        return normalized == null || NONE.equals(normalized);
    }

    /** An Indian mobile typed at the desk: 10 digits starting 6-9, optionally with +91 or 0 in front. */
    public static boolean isValidIndianMobile(String raw) {
        String n = normalize(raw);
        return n != null && n.length() == 12 && n.startsWith("91") && "6789".indexOf(n.charAt(2)) >= 0;
    }

    /** True for names that are really a phone number ("+91 98450 12345"), which must not go on a public screen. */
    public static boolean looksLikePhone(String s) {
        if (s == null) return false;
        String digits = s.replaceAll("[^0-9]", "");
        return digits.length() >= 7 && s.replaceAll("[0-9+\\s()-]", "").isEmpty();
    }

    /** 919845012345 -> +91 98450 12345 */
    public static String pretty(String normalized) {
        if (normalized == null || NONE.equals(normalized)) return null;
        if (normalized.length() == 12 && normalized.startsWith("91")) {
            String n = normalized.substring(2);
            return "+91 " + n.substring(0, 5) + " " + n.substring(5);
        }
        return "+" + normalized;
    }
}
