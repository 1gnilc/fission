package com.gnilc.fission.customer;

import java.util.Set;

/** Shared format of supported phone identities, independent of registration eligibility. */
public final class PhoneIdentityRules {
    public static final Set<String> SUPPORTED_DIAL_CODES = Set.of("1", "234");

    private PhoneIdentityRules() {
    }

    public static boolean isNationalNumber(String phone) {
        return phone != null && phone.matches("[0-9]{1,15}");
    }
}
