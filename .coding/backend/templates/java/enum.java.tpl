package {{basePackage}}.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

@Getter
public enum {{resourceName}}Status {
    ENABLED("enabled"),
    DISABLED("disabled");

    @EnumValue
    @JsonValue
    private final String value;

    {{resourceName}}Status(String value) {
        this.value = value;
    }

    @JsonCreator
    public static {{resourceName}}Status fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Arrays.stream(values())
                .filter(status -> status.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported {{resourceName}} status"));
    }
}
