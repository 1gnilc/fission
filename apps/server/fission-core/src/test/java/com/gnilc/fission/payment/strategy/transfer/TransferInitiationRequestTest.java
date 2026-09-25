package com.gnilc.fission.payment.strategy.transfer;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class TransferInitiationRequestTest {
    private static final URI ENDPOINT = URI.create("https://provider.test/transfer");
    private static final URI CALLBACK_URL = URI.create(
            "https://api.test/callback/transfer/PT20260902010203000000000");
    private static final String TRANSACTION_NO = "PT20260902010203000000000";
    private static final String SECRET = "sensitive-transfer-secret";
    private static final String ACCOUNT_NUMBER = "0123456789";
    private static final Instant INITIATED_AT =
            Instant.parse("2026-09-02T01:02:03Z");

    @Test
    void acceptsExactlyOneProviderExecutionIdentity() {
        TransferInitiationRequest channelCodeRequest = request(
                config(null, "BANK_TRANSFER"), recipient());
        TransferInitiationRequest appIdRequest = request(
                config("10001", null), recipient());

        assertThat(channelCodeRequest.getConfig().getProviderChannelCode())
                .isEqualTo("BANK_TRANSFER");
        assertThat(appIdRequest.getConfig().getAppId()).isEqualTo("10001");
    }

    @Test
    void missingConfigIdentifiesTheFailedFact() {
        assertInvalid("Transfer config is missing",
                () -> request(null, recipient()));
    }

    @Test
    void invalidEndpointIdentifiesTheFailedFact() {
        TransferChannelConfig config = new TransferChannelConfig(
                "merchant-1",
                null,
                "BANK_TRANSFER",
                URI.create("/relative"),
                SECRET,
                null);

        assertInvalid("Transfer Endpoint is invalid",
                () -> request(config, recipient()));
    }

    @Test
    void invalidCallbackUrlIdentifiesTheFailedFact() {
        assertInvalid("Transfer Callback URL is invalid",
                () -> new TransferInitiationRequest(
                        config(null, "BANK_TRANSFER"),
                        TRANSACTION_NO,
                        new BigDecimal("100"),
                        INITIATED_AT,
                        URI.create("/relative"),
                        "Withdrawal " + TRANSACTION_NO,
                        recipient()));
    }

    @Test
    void missingRecipientIdentifiesTheFailedFact() {
        assertInvalid("Transfer Recipient is missing",
                () -> request(config(null, "BANK_TRANSFER"), null));
    }

    @Test
    void invalidAmountIdentifiesTheFailedFact() {
        assertInvalid("Transfer Amount is invalid",
                () -> new TransferInitiationRequest(
                        config(null, "BANK_TRANSFER"),
                        TRANSACTION_NO,
                        BigDecimal.ZERO,
                        INITIATED_AT,
                        CALLBACK_URL,
                        "Withdrawal " + TRANSACTION_NO,
                        recipient()));
    }

    @Test
    void missingInitiatedAtIdentifiesTheFailedFact() {
        assertInvalid("Transfer Initiated At is missing",
                () -> new TransferInitiationRequest(
                        config(null, "BANK_TRANSFER"),
                        TRANSACTION_NO,
                        new BigDecimal("100"),
                        null,
                        CALLBACK_URL,
                        "Withdrawal " + TRANSACTION_NO,
                        recipient()));
    }

    @Test
    void invalidProviderExecutionIdentityIdentifiesTheFailedFact() {
        assertInvalid("Transfer Provider execution identity is invalid",
                () -> request(config(null, null), recipient()));
        assertInvalid("Transfer Provider execution identity is invalid",
                () -> request(config("10001", "BANK_TRANSFER"), recipient()));
    }

    @Test
    void missingMerchantIdIdentifiesTheFailedFact() {
        TransferChannelConfig config = new TransferChannelConfig(
                null, null, "BANK_TRANSFER", ENDPOINT, SECRET, null);

        assertInvalid("Transfer Merchant ID is missing",
                () -> request(config, recipient()));
    }

    @Test
    void missingSecretIdentifiesTheFailedFact() {
        TransferChannelConfig config = new TransferChannelConfig(
                "merchant-1", null, "BANK_TRANSFER", ENDPOINT, null, null);

        assertInvalid("Transfer Secret is missing",
                () -> request(config, recipient()));
    }

    @Test
    void missingTransactionNumberIdentifiesTheFailedFact() {
        assertInvalid("Payment Transaction Number is missing",
                () -> new TransferInitiationRequest(
                        config(null, "BANK_TRANSFER"),
                        null,
                        new BigDecimal("100"),
                        INITIATED_AT,
                        CALLBACK_URL,
                        "Withdrawal " + TRANSACTION_NO,
                        recipient()));
    }

    @Test
    void missingDescriptionIdentifiesTheFailedFact() {
        assertInvalid("Transfer Description is missing",
                () -> new TransferInitiationRequest(
                        config(null, "BANK_TRANSFER"),
                        TRANSACTION_NO,
                        new BigDecimal("100"),
                        INITIATED_AT,
                        CALLBACK_URL,
                        null,
                        recipient()));
    }

    @Test
    void missingProviderBankCodeIdentifiesTheFailedFact() {
        assertInvalid("Provider Bank Code is missing",
                () -> request(
                        config(null, "BANK_TRANSFER"),
                        new TransferRecipient(null, "Test Bank", "Ada Okafor", ACCOUNT_NUMBER, "234", "8012345678")));
    }

    @Test
    void missingAccountHolderIdentifiesTheFailedFact() {
        assertInvalid("Account Holder is missing",
                () -> request(
                        config(null, "BANK_TRANSFER"),
                        new TransferRecipient("044", "Test Bank", null, ACCOUNT_NUMBER, "234", "8012345678")));
    }

    @Test
    void missingAccountNumberIdentifiesTheFailedFact() {
        assertInvalid("Account Number is missing",
                () -> request(
                        config(null, "BANK_TRANSFER"),
                        new TransferRecipient("044", "Test Bank", "Ada Okafor", null, "234", "8012345678")));
    }

    private TransferInitiationRequest request(
            TransferChannelConfig config,
            TransferRecipient recipient) {
        return new TransferInitiationRequest(
                config,
                TRANSACTION_NO,
                new BigDecimal("100"),
                INITIATED_AT,
                CALLBACK_URL,
                "Withdrawal " + TRANSACTION_NO,
                recipient);
    }

    private TransferChannelConfig config(
            String appId,
            String providerChannelCode) {
        return new TransferChannelConfig(
                "merchant-1",
                appId,
                providerChannelCode,
                ENDPOINT,
                SECRET,
                null);
    }

    private TransferRecipient recipient() {
        return new TransferRecipient("044", "Test Bank", "Ada Okafor", ACCOUNT_NUMBER, "234", "8012345678");
    }

    private void assertInvalid(String message, Runnable invocation) {
        assertThatIllegalArgumentException()
                .isThrownBy(invocation::run)
                .withMessage(message)
                .withMessageNotContaining(SECRET)
                .withMessageNotContaining(ACCOUNT_NUMBER)
                .withMessageNotContaining("Ada Okafor");
    }
}
