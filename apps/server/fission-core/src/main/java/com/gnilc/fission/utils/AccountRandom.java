package com.gnilc.fission.utils;

import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/** Generates syntactically valid contact details, never a verified customer identity. */
public final class AccountRandom {
    private static final String[] GIVEN_NAMES = {
            "Ada", "Amara", "Daniel", "David", "Grace", "James", "Joy", "Mary", "Peter", "Sarah"
    };
    private static final String[] FAMILY_NAMES = {
            "Adams", "Brown", "Clark", "Davis", "Evans", "Harris", "Jones", "Miller", "Smith", "Wilson"
    };
    private static final int EMAIL_LOCAL_LENGTH = 20;
    private static final Pattern DOMAIN = Pattern.compile(
            "(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}");

    private AccountRandom() {
    }

    public static String randomName() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return GIVEN_NAMES[random.nextInt(GIVEN_NAMES.length)] + " "
                + FAMILY_NAMES[random.nextInt(FAMILY_NAMES.length)];
    }

    public static String randomEmail() {
        return randomEmail("gmail.com");
    }

    public static String randomPhone() {
        return randomPhone("234");
    }

    public static String randomEmail(String domain) {
        if (domain == null || domain.length() + EMAIL_LOCAL_LENGTH + 1 > 254 || !DOMAIN.matcher(domain).matches()) {
            throw new IllegalArgumentException("Invalid email domain");
        }
        return characters("abcdefghijklmnopqrstuvwxyz0123456789", EMAIL_LOCAL_LENGTH) + "@" + domain;
    }

    public static String randomPhone(String dialCode) {
        return dialCode + characters("0123456789", PhoneNumberRules.nationalLength(dialCode));
    }

    private static String characters(String alphabet, int length) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        StringBuilder result = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            result.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return result.toString();
    }
}
