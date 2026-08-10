# 可迁移支持契约

本文件为离线案例定义最小语义类型。它们不是要求项目照搬的公共库；目标项目应映射到已有等价能力。

为便于连续阅读，部分代码块并列展示多个类型。落地为 Java 源码时，每个顶层 `public` 类型必须放入与类型同名的独立文件。

## 统一响应

```java
package com.example.support;

import lombok.Getter;

@Getter
public class ApiResponse<T> {
    private final String code;
    private final String message;
    private final T data;

    private ApiResponse(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>("SUCCESS", "Success", data);
    }

    public static ApiResponse<Void> success() {
        return success(null);
    }

    public static <T> ApiResponse<T> error(String code, String message, T data) {
        return new ApiResponse<>(code, message, data);
    }
}
```

`ApiResponse.code` 是业务码，HTTP 状态由 `ResponseEntity` 或 Web 框架设置，遵循 `API-014`。

## 异常分类

```java
package com.example.support;

public abstract class ApplicationException extends RuntimeException {
    private final String code;

    protected ApplicationException(String code, String message) {
        super(message);
        this.code = code;
    }

    protected ApplicationException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}

public final class InvalidInputException extends ApplicationException {
    public InvalidInputException(String message) {
        super("ARGUMENT_INVALID", message);
    }
}

public final class ResourceNotFoundException extends ApplicationException {
    public ResourceNotFoundException(String message) {
        super("NOT_FOUND", message);
    }
}

public final class BusinessConflictException extends ApplicationException {
    public BusinessConflictException(String message) {
        super("CONFLICT", message);
    }

    public BusinessConflictException(String message, Throwable cause) {
        super("CONFLICT", message, cause);
    }
}
```

实际 Java 中每个 `public` 类型应放在独立文件，本段为离线阅读而并列展示，遵循 `ERR-001` 至 `ERR-004`。

## 校验守卫

```java
package com.example.support;

public final class Guard {
    private Guard() {
    }

    public static void input(boolean expression, String message) {
        if (!expression) {
            throw new InvalidInputException(message);
        }
    }

    public static void found(boolean expression, String message) {
        if (!expression) {
            throw new ResourceNotFoundException(message);
        }
    }

    public static void state(boolean expression, String message) {
        if (!expression) {
            throw new BusinessConflictException(message);
        }
    }
}
```

## 消息解析

```java
package com.example.support;

public interface Messages {
    String get(String code, Object... arguments);
}

@Component
final class SpringMessages implements Messages {
    private final MessageSource source;

    SpringMessages(MessageSource source) {
        this.source = source;
    }

    @Override
    public String get(String code, Object... arguments) {
        return source.getMessage(code, arguments, code, LocaleContextHolder.getLocale());
    }
}
```

## 分页合同

```java
package com.example.support;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import lombok.Data;
import lombok.Getter;

@Data
public class PageParams {
    private static final long DEFAULT_CURRENT_PAGE = 1L;
    private static final long DEFAULT_PAGE_SIZE = 20L;
    private static final long MAX_PAGE_SIZE = 200L;

    private Long currentPage;
    private Long pageSize;

    public <T> IPage<T> getPage() {
        long safeSize = pageSize == null ? DEFAULT_PAGE_SIZE : Math.max(1L, Math.min(pageSize, MAX_PAGE_SIZE));
        long safeCurrent = currentPage == null ? DEFAULT_CURRENT_PAGE : Math.max(1L, currentPage);
        safeCurrent = Math.min(safeCurrent, Long.MAX_VALUE / safeSize);
        return new Page<>(safeCurrent, safeSize);
    }
}

@Getter
public class PageResult<T> {
    private final long currentPage;
    private final long pageSize;
    private final long totalCount;
    private final long totalPage;
    private final List<T> list;

    public PageResult(long currentPage, long pageSize, long totalCount, List<T> list) {
        this.currentPage = currentPage;
        this.pageSize = pageSize;
        this.totalCount = totalCount;
        this.totalPage = pageSize == 0 ? 0 : (totalCount + pageSize - 1) / pageSize;
        this.list = List.copyOf(list);
    }
}
```

生产项目还需配置：普通 `Long` ID 按字符串输出，以上分页元数据按数字输出，遵循 `TYP-003`。

## 字符串属性规范化

```java
package com.example.support;

import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;

import java.beans.PropertyDescriptor;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class StringPropertyNormalizer {
    private StringPropertyNormalizer() {
    }

    public static void trimToNull(Object target, String... excludedProperties) {
        Objects.requireNonNull(target, "target");
        Set<String> exclusions = Arrays.stream(
                        excludedProperties == null ? new String[0] : excludedProperties)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        BeanWrapper wrapper = new BeanWrapperImpl(target);
        Arrays.stream(wrapper.getPropertyDescriptors())
                .filter(property -> property.getPropertyType() == String.class)
                .map(PropertyDescriptor::getName)
                .filter(property -> !exclusions.contains(property))
                .filter(wrapper::isReadableProperty)
                .filter(wrapper::isWritableProperty)
                .forEach(property -> {
                    String value = (String) wrapper.getPropertyValue(property);
                    if (value != null) {
                        String trimmed = value.trim();
                        wrapper.setPropertyValue(property, trimmed.isEmpty() ? null : trimmed);
                    }
                });
    }
}
```

密码、令牌和签名字段必须通过 `excludedProperties` 排除，遵循 `VAL-007`。
