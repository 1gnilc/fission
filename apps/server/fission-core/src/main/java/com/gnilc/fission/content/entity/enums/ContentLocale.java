package com.gnilc.fission.content.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 编辑内容支持的语言及固定语言代码。 */
public enum ContentLocale {
    /** 英语，协议代码 en-US；所有已保存内容必须有此回退版本。 */
    ENGLISH("en-US"),
    /** 豪萨语，协议代码 ha-NG；缺少版本时回退英语。 */
    HAUSA("ha-NG"),
    /** 约鲁巴语，协议代码 yo-NG；缺少版本时回退英语。 */
    YORUBA("yo-NG");

    /** 数据库和 JSON 共用的固定语言代码。 */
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
