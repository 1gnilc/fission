package com.gnilc.fission.payment;


import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

public final class PaymentBankChannelTags {
    private static final int MAX_STORED_LENGTH = 4000;

    private PaymentBankChannelTags() {
    }

    public static String serialize(Collection<Long> values) {
        if (values == null) {
            throw new IllegalArgumentException("Channel Tags are required");
        }
        TreeSet<Long> canonical = new TreeSet<>();
        for (Long value : values) {
            if (value == null || value <= 0) {
                throw new IllegalArgumentException(
                        "Channel Tags must contain positive integers");
            }
            canonical.add(value);
        }
        String result = canonical.stream()
                .map(String::valueOf)
                .reduce((left, right) -> left + "," + right)
                .orElse("");
        if (result.length() > MAX_STORED_LENGTH) {
            throw new IllegalArgumentException("Channel Tags are too long");
        }
        return result;
    }

    public static List<Long> parse(String value) {
        if (value == null || value.isEmpty()) {
            return List.of();
        }
        return Stream.of(value.split(","))
                .map(Long::valueOf)
                .toList();
    }

    public static String union(String stored, Collection<Long> additions) {
        TreeSet<Long> merged = new TreeSet<>(parse(stored));
        if (additions == null) {
            throw new IllegalArgumentException("Channel Tags are required");
        }
        merged.addAll(additions);
        return serialize(merged);
    }
}
