package com.gnilc.fission.content.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Supported editorial Content Locales. */
public enum ContentLocale {
    ENGLISH("en-US"),
    HAUSA("ha-NG"),
    YORUBA("yo-NG");

    @EnumValue
    @JsonValue
    private final String value;

    ContentLocale(String value) {
        this.value = value;
    }

    @JsonCreator
    public static ContentLocale fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (ContentLocale locale : values()) {
            if (locale.value.equals(value)) {
                return locale;
            }
        }
        throw new IllegalArgumentException("Unsupported Content Locale");
    }

    public String value() {
        return value;
    }
}
