# 完整模块：Controller

```java
@RestController
@RequestMapping("/catalog/items")
public class CatalogItemController {
    private final CatalogItemService catalogItemService;

    public CatalogItemController(CatalogItemService catalogItemService) {
        this.catalogItemService = catalogItemService;
    }

    @PostMapping("/page")
    public ApiResponse<PageResult<CatalogItemVo>> getCatalogItemPage(
            @RequestBody CatalogItemPageDto dto) {
        return ApiResponse.success(catalogItemService.getCatalogItemPage(dto));
    }

    @PostMapping
    public ApiResponse<Long> createCatalogItem(@RequestBody CreateCatalogItemDto dto) {
        return ApiResponse.success(catalogItemService.createCatalogItem(dto));
    }

    @PutMapping("/{catalogItemId}")
    public ApiResponse<Void> updateCatalogItem(
            @PathVariable Long catalogItemId,
            @RequestBody UpdateCatalogItemDto dto) {
        // 路径 ID 是更新目标的唯一来源，不信任请求体中的另一个目标 ID。
        dto.setCatalogItemId(catalogItemId);
        catalogItemService.updateCatalogItem(dto);
        return ApiResponse.success();
    }

    @DeleteMapping("/{catalogItemId}")
    public ApiResponse<Void> removeCatalogItem(@PathVariable Long catalogItemId) {
        catalogItemService.removeCatalogItem(catalogItemId);
        return ApiResponse.success();
    }
}
```

## 说明

- Controller 只有传输解析、一次 Service 委托和响应构造，遵循 `API-001`、`API-002`。
- 使用构造器注入，遵循 `API-003`、`CFG-001`。
- 请求和响应不暴露 BO，遵循 `API-009`、`API-015`。
- 业务异常交给统一异常处理器，遵循 `API-004`、`ERR-009`。
- HTTP 状态和业务响应码分离，遵循 `API-014`。

若目标项目认为 DTO 不应被 Controller 修改，可以让 Service 方法接收 `catalogItemId` 与 DTO 两个参数；关键是目标 ID 只能有一个可信来源。
