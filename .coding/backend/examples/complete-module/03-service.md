# 完整模块：Service

## 接口

```java
public interface CatalogItemService {
    PageResult<CatalogItemVo> getCatalogItemPage(CatalogItemPageDto dto);

    Long createCatalogItem(CreateCatalogItemDto dto);

    void updateCatalogItem(UpdateCatalogItemDto dto);

    void removeCatalogItem(Long catalogItemId);
}
```

## 实现

```java
@Service
public class CatalogItemServiceImpl
        extends ServiceImpl<CatalogItemDao, CatalogItemBo>
        implements CatalogItemService {
    private static final int MAX_CODE_LENGTH = 100;
    private static final int MAX_NAME_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    private final ApplicationEventPublisher eventPublisher;
    private final Messages messages;

    public CatalogItemServiceImpl(
            ApplicationEventPublisher eventPublisher,
            Messages messages) {
        this.eventPublisher = eventPublisher;
        this.messages = messages;
    }

    @Override
    public PageResult<CatalogItemVo> getCatalogItemPage(CatalogItemPageDto dto) {
        Guard.input(dto != null, messages.get("catalog.item.query.required"));
        normalize(dto);
        IPage<CatalogItemBo> page = lambdaQuery()
                .eq(dto.getCode() != null, CatalogItemBo::getCode, dto.getCode())
                .like(dto.getName() != null, CatalogItemBo::getName, dto.getName())
                .eq(dto.getStatus() != null, CatalogItemBo::getStatus, dto.getStatus())
                .page(dto.getPage());
        List<CatalogItemVo> list = page.getRecords().stream()
                .map(this::toVo)
                .toList();
        return new PageResult<>(page.getCurrent(), page.getSize(), page.getTotal(), list);
    }

    @Transactional
    @Override
    public Long createCatalogItem(CreateCatalogItemDto dto) {
        Guard.input(dto != null, messages.get("catalog.item.information.required"));
        normalize(dto);
        validateCandidate(dto.getCode(), dto.getName(), dto.getStatus(), dto.getDescription());
        Guard.state(findByCode(dto.getCode()).isEmpty(), messages.get("catalog.item.code.exists"));

        CatalogItemBo item = new CatalogItemBo();
        item.setCode(dto.getCode());
        item.setName(dto.getName());
        item.setStatus(dto.getStatus());
        item.setDescription(dto.getDescription());
        save(item);

        eventPublisher.publishEvent(new CatalogItemChangedEvent(
                item.getId(), CatalogItemChangedEvent.Action.CREATED));
        return item.getId();
    }

    @Transactional
    @Override
    public void updateCatalogItem(UpdateCatalogItemDto dto) {
        Guard.input(dto != null, messages.get("catalog.item.information.required"));
        Guard.input(dto.getCatalogItemId() != null, messages.get("catalog.item.selection.required"));
        normalize(dto);

        CatalogItemBo item = getById(dto.getCatalogItemId());
        Guard.found(item != null, messages.get("catalog.item.update.notFound"));
        validateCandidate(dto.getCode(), dto.getName(), dto.getStatus(), dto.getDescription());

        Optional<CatalogItemBo> duplicate = findByCode(dto.getCode());
        Guard.state(duplicate.isEmpty() || duplicate.get().getId().equals(item.getId()),
                messages.get("catalog.item.code.exists"));

        item.setCode(dto.getCode());
        item.setName(dto.getName());
        item.setStatus(dto.getStatus());
        item.setDescription(dto.getDescription()); // 完整更新允许写入 null。
        updateById(item);

        eventPublisher.publishEvent(new CatalogItemChangedEvent(
                item.getId(), CatalogItemChangedEvent.Action.UPDATED));
    }

    @Transactional
    @Override
    public void removeCatalogItem(Long catalogItemId) {
        Guard.input(catalogItemId != null, messages.get("catalog.item.selection.required"));
        CatalogItemBo item = getById(catalogItemId);
        Guard.found(item != null, messages.get("catalog.item.remove.notFound"));

        item.setCode(item.getCode() + "_deleted_" + item.getId());
        updateById(item);
        removeById(item.getId());
        eventPublisher.publishEvent(new CatalogItemChangedEvent(
                item.getId(), CatalogItemChangedEvent.Action.REMOVED));
    }

    private Optional<CatalogItemBo> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(lambdaQuery()
                .eq(CatalogItemBo::getCode, code)
                .one());
    }

    private void validateCandidate(
            String code,
            String name,
            CatalogItemStatus status,
            String description) {
        Guard.input(code != null, messages.get("catalog.item.code.required"));
        Guard.input(name != null, messages.get("catalog.item.name.required"));
        Guard.input(status != null, messages.get("catalog.item.status.required"));
        Guard.input(code.codePointCount(0, code.length()) <= MAX_CODE_LENGTH,
                messages.get("catalog.item.code.tooLong", MAX_CODE_LENGTH));
        Guard.input(name.codePointCount(0, name.length()) <= MAX_NAME_LENGTH,
                messages.get("catalog.item.name.tooLong", MAX_NAME_LENGTH));
        Guard.input(description == null
                        || description.codePointCount(0, description.length()) <= MAX_DESCRIPTION_LENGTH,
                messages.get("catalog.item.description.tooLong", MAX_DESCRIPTION_LENGTH));
    }

    private void normalize(Object dto) {
        StringPropertyNormalizer.trimToNull(dto);
    }

    private CatalogItemVo toVo(CatalogItemBo item) {
        CatalogItemVo vo = new CatalogItemVo();
        vo.setId(item.getId());
        vo.setCode(item.getCode());
        vo.setName(item.getName());
        vo.setStatus(item.getStatus());
        vo.setDescription(item.getDescription());
        vo.setCreateTime(item.getCreateTime());
        vo.setUpdateTime(item.getUpdateTime());
        return vo;
    }
}
```

代码顺序体现 `SVC-007`。数据库唯一索引仍是并发正确性的最终保证，Service 预查只提供友好错误，遵循 `VAL-015`。
