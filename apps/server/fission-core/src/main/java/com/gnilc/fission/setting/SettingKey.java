package com.gnilc.fission.setting;

import lombok.Getter;

import java.util.function.Function;

/** 后端注册的带业务类型的运行时配置定义，负责持久化字符串与业务值转换。 */
public final class SettingKey<T> {
    /** 配置的唯一注册名称。 */
    @Getter
    private final String name;
    /** 将已存储规范字符串解析为业务值的函数，非法内容应拒绝。 */
    private final Function<String, T> parser;
    /** 将业务值格式化为规范持久化字符串的函数，兼做值校验。 */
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
