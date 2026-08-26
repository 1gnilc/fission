package com.gnilc.common.jackson;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.ContextualSerializer;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Serializes an annotated {@link BigDecimal} without rounding or exponent notation. */
public final class FormatBigDecimalSerializer
        extends StdSerializer<BigDecimal>
        implements ContextualSerializer {
    private final int minScale;
    private final boolean writeAsString;

    public FormatBigDecimalSerializer() {
        this(FormatBigDecimal.DEFAULT_MIN_SCALE,
                FormatBigDecimal.DEFAULT_WRITE_AS_STRING);
    }

    private FormatBigDecimalSerializer(
            int minScale,
            boolean writeAsString) {
        super(BigDecimal.class);
        if (minScale < 0) {
            throw new IllegalArgumentException(
                    "BigDecimal JSON minimum scale cannot be negative");
        }
        this.minScale = minScale;
        this.writeAsString = writeAsString;
    }

    @Override
    public void serialize(
            BigDecimal value,
            JsonGenerator generator,
            SerializerProvider serializers) throws IOException {
        String formatted = format(value);
        if (writeAsString) {
            generator.writeString(formatted);
        } else {
            generator.writeNumber(formatted);
        }
    }

    @Override
    public JsonSerializer<?> createContextual(
            SerializerProvider serializers,
            BeanProperty property) throws JsonMappingException {
        if (property == null) {
            return this;
        }
        FormatBigDecimal format = property.getAnnotation(
                FormatBigDecimal.class);
        if (format == null) {
            format = property.getContextAnnotation(FormatBigDecimal.class);
        }
        return format == null
                ? this
                : new FormatBigDecimalSerializer(
                        format.minScale(), format.writeAsString());
    }

    private String format(BigDecimal value) {
        int meaningfulScale = Math.max(
                value.stripTrailingZeros().scale(), 0);
        return value.setScale(
                Math.max(minScale, meaningfulScale),
                RoundingMode.UNNECESSARY).toPlainString();
    }
}
