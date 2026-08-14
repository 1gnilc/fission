package com.gnilc.novum.utils;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

/** 业务 Transaction ID 生成与格式校验。 */
public final class IdUtils {
    private static final DateTimeFormatter TXN_TIME_FORMATTER =
            new DateTimeFormatterBuilder()
                    .appendPattern("uuuuMMddHHmmssSSS")
                    .toFormatter(Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);
    private static final SecureRandom RANDOM = new SecureRandom();

    private IdUtils() {
    }

    public static String generateTxnId() {
        String timestamp = TXN_TIME_FORMATTER.format(
                LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
        return "PT" + timestamp + String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    public static boolean isValidTxnId(String txnId) {
        if (txnId == null || txnId.length() != 25
                || !txnId.startsWith("PT")
                || !txnId.substring(2).chars().allMatch(Character::isDigit)) {
            return false;
        }
        try {
            LocalDateTime.parse(txnId.substring(2, 19), TXN_TIME_FORMATTER);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }
}
