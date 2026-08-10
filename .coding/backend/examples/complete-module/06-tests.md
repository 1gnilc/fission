# 完整模块：测试

## Service 单元测试

```java
class CatalogItemServiceImplTest {
    @Test
    void createCatalogItemRejectsWhitespaceOnlyNameBeforeWriting() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        Messages messages = testMessages();
        CatalogItemServiceImpl service = spy(new CatalogItemServiceImpl(publisher, messages));
        CreateCatalogItemDto dto = new CreateCatalogItemDto();
        dto.setCode("item-code");
        dto.setName("   ");
        dto.setStatus(CatalogItemStatus.ENABLED);

        assertThatThrownBy(() -> service.createCatalogItem(dto))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("Catalog item name is required.");
        verify(service, never()).save(any(CatalogItemBo.class));
        verifyNoInteractions(publisher);
    }

    @ParameterizedTest
    @ValueSource(ints = {99, 100})
    void createCatalogItemAcceptsCodeWithinLimit(int length) {
        // 构造有效 DTO，stub 唯一性和保存，然后断言写入。
    }

    @Test
    void updateCatalogItemClearsNullableDescription() {
        // 当前 BO 有 description，请求为 null，断言 updateById 收到 null。
    }
}
```

## Mapper 集成测试

```java
@MybatisPlusTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class CatalogItemMapperIT {
    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.0");

    @Autowired
    private CatalogItemDao catalogItemDao;

    @Test
    void completeUpdatePersistsNullDescription() {
        CatalogItemBo item = validItem();
        item.setDescription("Before");
        catalogItemDao.insert(item);

        item.setDescription(null);
        catalogItemDao.updateById(item);

        assertThat(catalogItemDao.selectById(item.getId()).getDescription()).isNull();
    }
}
```

## API 测试重点

```text
POST /catalog/items
- 有效输入返回成功业务码和字符串 ID
- 非法 JSON 返回 HTTP 400
- 纯空白名称返回稳定无效参数错误
- 重复 code 返回稳定冲突错误且不暴露索引名

PUT /catalog/items/{id}
- null description 清空数据库字段
- 不存在 ID 返回 HTTP 404 或项目统一合同

GET/POST page endpoint
- ID 是 JSON 字符串
- currentPage/pageSize/totalCount/totalPage 是 JSON 数字
```

测试分层和环境遵循 `TST-001` 至 `TST-020`。
