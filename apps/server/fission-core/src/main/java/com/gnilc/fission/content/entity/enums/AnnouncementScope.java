package com.gnilc.fission.content.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Recipient scope of an Announcement. */
public enum AnnouncementScope {
    ALL_CUSTOMERS("ALL_CUSTOMERS"),
    SPECIFIC_CUSTOMERS("SPECIFIC_CUSTOMERS");

    @EnumValue
    @JsonValue
    private final String value;

    AnnouncementScope(String value) {
        this.value = value;
    }

    @JsonCreator
    public static AnnouncementScope fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (AnnouncementScope scope : values()) {
            if (scope.value.equals(value)) {
                return scope;
            }
        }
        throw new IllegalArgumentException("Unsupported Announcement Scope");
    }

    public String value() {
        return value;
    }
}
