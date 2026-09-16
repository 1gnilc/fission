package com.gnilc.common.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StringRulesTest {
    @Test
    void singleSpacedTextAcceptsUnicodeAndSingleInternalSpaces() {
        assertThat(StringRules.isSingleSpacedText(
                "Àda 😀 Okafor", 100)).isTrue();
    }

    @Test
    void singleSpacedTextRejectsBoundaryRepeatedAndNonAsciiWhitespace() {
        assertThat(StringRules.isSingleSpacedText(" Ada", 100)).isFalse();
        assertThat(StringRules.isSingleSpacedText("Ada  Okafor", 100))
                .isFalse();
        assertThat(StringRules.isSingleSpacedText("Ada\tOkafor", 100))
                .isFalse();
    }

    @Test
    void edgeWhitespaceUsesUnicodeCodePoints() {
        assertThat(StringRules.hasEdgeWhitespace(" value\u2003"))
                .isTrue();
        assertThat(StringRules.hasEdgeWhitespace("value"))
                .isFalse();
    }
}
