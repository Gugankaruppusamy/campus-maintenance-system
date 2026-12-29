package com.campus.util;

/**
 * Minimal phone number handling — just enough to validate what a student
 * types at registration and to normalize it to E.164 (e.g. +919876543210)
 * for the SMS API, without pulling in a full phone-number library.
 */
public class PhoneUtil {

    /** Default country code applied when a number is entered without one (no leading '+'). */
    private static final String DEFAULT_COUNTRY_CODE = System.getProperty("sms.defaultCountryCode", "+91");

    /** True if, after stripping spaces/dashes/parens, this looks like a plausible phone number. */
    public static boolean isPlausible(String raw) {
        if (raw == null) return false;
        String digits = raw.replaceAll("[\\s\\-().]", "");
        return digits.matches("\\+?[0-9]{7,15}");
    }

    /** Strips formatting and applies the default country code if none was given, e.g. "98765 00001" -> "+919876500001". */
    public static String toE164(String raw) {
        String digits = raw.replaceAll("[\\s\\-().]", "");
        if (digits.startsWith("+")) return digits;
        return DEFAULT_COUNTRY_CODE + digits;
    }

    /**
     * Strips everything down to the last 10 digits, e.g. "+91 98765 00001" -> "9876500001".
     * Some Indian SMS gateways (Fast2SMS) want a plain 10-digit number, not E.164 —
     * the opposite of what Twilio wants.
     */
    public static String toLocalTenDigit(String raw) {
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.length() > 10) digits = digits.substring(digits.length() - 10);
        return digits;
    }
}
