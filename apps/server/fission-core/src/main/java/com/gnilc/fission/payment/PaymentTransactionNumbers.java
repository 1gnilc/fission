package com.gnilc.fission.payment;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

/** Payment Transaction Number 生成与格式校验。 */
public final class PaymentTransactionNumbers {
    private static final DateTimeFormatter TRANSACTION_TIME_FORMATTER =
            new DateTimeFormatterBuilder()
                    .appendPattern("uuuuMMddHHmmssSSS")
                    .toFormatter(Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);
    private static final SecureRandom RANDOM = new SecureRandom();

    private PaymentTransactionNumbers() {
    }

    public static String generate() {
        String timestamp = TRANSACTION_TIME_FORMATTER.format(
                LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
        return "PT" + timestamp + String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    public static boolean isValidFormat(String transactionNo) {
        if (transactionNo == null || transactionNo.length() != 25
                || !transactionNo.startsWith("PT")
                || !transactionNo.substring(2).chars().allMatch(Character::isDigit)) {
            return false;
        }
        try {
            LocalDateTime.parse(
                    transactionNo.substring(2, 19), TRANSACTION_TIME_FORMATTER);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }
}
