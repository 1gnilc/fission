package com.gnilc.fission.payment;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentBankChannelTagsTest {
    @Test
    void canonicalizesAndMergesPositiveIds() {
        assertThat(PaymentBankChannelTags.serialize(List.of(9L, 1L, 9L, 3L)))
                .isEqualTo("1,3,9");
        assertThat(PaymentBankChannelTags.union("1,9", List.of(3L, 9L)))
                .isEqualTo("1,3,9");
        assertThat(PaymentBankChannelTags.parse("1,3,9"))
                .containsExactly(1L, 3L, 9L);
    }

    @Test
    void rejectsMissingAndNonPositiveIds() {
        assertThatThrownBy(() -> PaymentBankChannelTags.serialize(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PaymentBankChannelTags.serialize(List.of(0L)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
