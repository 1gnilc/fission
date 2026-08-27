package com.gnilc.common.jackson;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Applies exact, plain-decimal JSON output rules to one {@code BigDecimal}. */
@Documented
@JacksonAnnotationsInside
@JsonSerialize(using = FormatBigDecimalSerializer.class)
@Retention(RetentionPolicy.RUNTIME)
@Target({
        ElementType.FIELD,
        ElementType.METHOD,
        ElementType.PARAMETER,
        ElementType.RECORD_COMPONENT
})
public @interface FormatBigDecimal {
    int DEFAULT_MIN_SCALE = 2;
    boolean DEFAULT_WRITE_AS_STRING = true;

    /** Minimum number of fractional digits retained in the JSON value. */
    int minScale() default DEFAULT_MIN_SCALE;

    /** Writes a JSON string by default to preserve decimal precision in clients. */
    boolean writeAsString() default DEFAULT_WRITE_AS_STRING;
}
