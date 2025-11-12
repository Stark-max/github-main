package com.axelor.apps.telephony.utils;

import java.util.Locale;

public class ContactNormalizer {

    private ContactNormalizer() {}

    public static String normalizeKgE164(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("\\D+", "");
        if (digits.startsWith("0")) digits = digits.substring(1);
        if (digits.startsWith("996")) digits = digits.substring(3);
        if (digits.length() != 9) return null;
        return "+996" + digits;
    }

    public static String canonicalEmail(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        return s.isEmpty() ? null : s;
    }
}
