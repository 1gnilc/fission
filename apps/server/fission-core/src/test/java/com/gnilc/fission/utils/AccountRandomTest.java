package com.gnilc.fission.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountRandomTest {
    @Test
    void generatesContactFormatsAndHonorsTheRequestedDomainAndCallingCode() {
        for (int index = 0; index < 20; index++) {
            assertThat(AccountRandom.randomName()).matches("[A-Z][a-z]+ [A-Z][a-z]+");
            assertThat(AccountRandom.randomEmail()).matches("[a-z0-9]+@gmail\\.com");
            assertThat(AccountRandom.randomEmail("mail.example.org")).matches("[a-z0-9]+@mail\\.example\\.org");
            assertThat(AccountRandom.randomPhone()).matches("234[0-9]{10}");
            assertThat(AccountRandom.randomPhone("234")).matches("234[0-9]{10}");
        }
    }

    @Test
    void rejectsUnsupportedCallingCodesAndMalformedEmailDomains() {
        assertThatThrownBy(() -> AccountRandom.randomPhone("1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AccountRandom.randomEmail("@gmail.com")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AccountRandom.randomEmail("mail..test")).isInstanceOf(IllegalArgumentException.class);
    }
}
