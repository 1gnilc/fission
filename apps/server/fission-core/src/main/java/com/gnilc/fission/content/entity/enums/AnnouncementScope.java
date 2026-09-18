package com.gnilc.fission.content.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 公告受众范围的固定持久化与 JSON 协议值。 */
public enum AnnouncementScope {
    /** 面向全部客户，匿名访问者也可读取已启用公告。 */
    ALL_CUSTOMERS("ALL_CUSTOMERS"),
    /** 仅面向明确选择的客户收件人，需登录且匹配收件人集合。 */
    SPECIFIC_CUSTOMERS("SPECIFIC_CUSTOMERS");

    /** 数据库和 JSON 共用的固定受众范围编码。 */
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
