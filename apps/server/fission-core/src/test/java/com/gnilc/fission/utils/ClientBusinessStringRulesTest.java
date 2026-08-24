package com.gnilc.fission.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientBusinessStringRulesTest {
    @Test
    void canonicalDisplayNameAcceptsUnicodeAndSingleInternalSpaces() {
        assertThat(ClientBusinessStringRules.isCanonicalDisplayName(
                "Àda 😀 Okafor", 100)).isTrue();
    }

    @Test
    void canonicalDisplayNameRejectsBoundaryRepeatedAndNonAsciiWhitespace() {
        assertThat(ClientBusinessStringRules.isCanonicalDisplayName(" Ada", 100)).isFalse();
        assertThat(ClientBusinessStringRules.isCanonicalDisplayName("Ada  Okafor", 100))
                .isFalse();
        assertThat(ClientBusinessStringRules.isCanonicalDisplayName("Ada\tOkafor", 100))
                .isFalse();
    }

    @Test
    void boundaryWhitespaceUsesUnicodeCodePoints() {
        assertThat(ClientBusinessStringRules.hasBoundaryWhitespace(" value\u2003"))
                .isTrue();
        assertThat(ClientBusinessStringRules.hasBoundaryWhitespace("value"))
                .isFalse();
    }
}
