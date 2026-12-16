package com.gnilc.fission.utils;

import com.fasterxml.jackson.databind.util.StdConverter;

import java.math.BigDecimal;

/** Reject fractional input that Jackson would otherwise truncate to an integer. */
public class ExactIntegerConverter extends StdConverter<BigDecimal, Integer> {
    @Override
    public Integer convert(BigDecimal value) {
        return value.intValueExact();
    }
}
