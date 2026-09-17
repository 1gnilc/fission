package com.gnilc.fission.utils;

import java.util.Map;

/** Supported international contact numbers; Customer login identities have separate rules. */
public final class PhoneNumberRules {
    private static final Map<String, Integer> NATIONAL_LENGTHS = Map.of("234", 10);

    private PhoneNumberRules() {
    }

    public static boolean isSupportedDialCode(String dialCode) {
        return dialCode != null && NATIONAL_LENGTHS.containsKey(dialCode);
    }

    public static int nationalLength(String dialCode) {
        if (!isSupportedDialCode(dialCode)) {
            throw new IllegalArgumentException("Unsupported country calling code");
        }
        return NATIONAL_LENGTHS.get(dialCode);
    }

    public static boolean isValid(String dialCode, String phone) {
        return isSupportedDialCode(dialCode) && phone != null
                && phone.length() == nationalLength(dialCode)
                && phone.chars().allMatch(character -> character >= '0' && character <= '9');
    }
}
