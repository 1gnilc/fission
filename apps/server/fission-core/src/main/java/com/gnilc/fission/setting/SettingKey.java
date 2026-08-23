package com.gnilc.fission.setting;

import lombok.Getter;

import java.util.function.Function;

/**
 * 一个由后端注册的 typed Setting 定义。
 *
 * @param <T> 业务值类型
 */
public final class SettingKey<T> {
    /**
     * -- GETTER --
     * 获取 Setting 的唯一名称。
     */
    @Getter
    private final String name;
    private final Function<String, T> parser;
    private final Function<T, String> formatter;

    /** 创建 typed Setting 定义。 */
    SettingKey(String name, Function<String, T> parser, Function<T, String> formatter) {
        this.name = name;
        this.parser = parser;
        this.formatter = formatter;
    }

    /** 将持久化字符串解析为业务值。 */
    public T parse(String value) {
        return parser.apply(value);
    }

    /** 将业务值格式化为规范持久化字符串。 */
    public String format(T value) {
        return formatter.apply(value);
    }
}
