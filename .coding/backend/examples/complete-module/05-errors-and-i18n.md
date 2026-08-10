# 完整模块：异常与国际化

## 消息资源

默认消息资源：

```properties
catalog.item.information.required=Catalog item information is required.
catalog.item.query.required=Catalog item query is required.
catalog.item.selection.required=A catalog item must be selected.
catalog.item.code.required=Catalog item code is required.
catalog.item.code.exists=A catalog item with this code already exists.
catalog.item.code.tooLong=Catalog item code must not exceed {0} characters.
catalog.item.name.required=Catalog item name is required.
catalog.item.name.tooLong=Catalog item name must not exceed {0} characters.
catalog.item.status.required=Catalog item status is required.
catalog.item.description.tooLong=Description must not exceed {0} characters.
catalog.item.update.notFound=The catalog item no longer exists. Refresh and try again.
catalog.item.remove.notFound=The catalog item no longer exists.
```

目标项目为每个支持语言提供相同键集合。消息键归资源模块所有，遵循 `ERR-005` 至 `ERR-007`。

## 统一异常处理器

```java
@RestControllerAdvice
public class RestExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidInput(InvalidInputException exception) {
        log.warn("Invalid request: {}", exception.getMessage());
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(exception.getCode(), exception.getMessage(), null));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException exception) {
        log.warn("Resource not found: {}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(exception.getCode(), exception.getMessage(), null));
    }

    @ExceptionHandler(BusinessConflictException.class)
    public ResponseEntity<ApiResponse<Void>> handleConflict(BusinessConflictException exception) {
        log.warn("Business conflict: {}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(exception.getCode(), exception.getMessage(), null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception exception) {
        log.error("Unhandled application exception", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("INTERNAL_ERROR", "An unexpected error occurred.", null));
    }
}
```

兜底处理器不把 `exception.getMessage()` 返回客户端，遵循 `ERR-008`、`ERR-011`。
