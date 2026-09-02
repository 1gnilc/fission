# 规则案例代码

本文件保存 `standard/rules.md` 引用的全部案例代码，可随 `.coding/backend` 整体迁移，不依赖原项目源码、仓库其他位置或外部链接。

案例由 `apps/server/gnilc-auth/gnilc-auth-rbac` 的实际代码压缩而成。省略号和未展开的测试 fixture 只代表与对应规则无关的重复字段、方法、导入或测试数据；规则涉及的类名、注解、类型、调用顺序和分支语义均来自该模块。

## `C01` Permission 资源分层

```java
// entity/bo/PermissionBo.java
@Data
@TableName("az_permission")
public class PermissionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer del;
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    private String code;
    private String name;
    private String targetIdentifier;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String targetQualifier;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    private Boolean publicAccess;
    private Boolean builtIn;
}

// entity/dto/PermissionDto.java
@Data
public class PermissionDto {
    private Long id;
    private String code;
    private String name;
    private String targetIdentifier;
    private String targetQualifier;
    private String remark;
    private Boolean publicAccess;
}

// entity/dto/PermissionQueryDto.java
@Data
public class PermissionQueryDto {
    private String code;
    private String name;
    private String targetIdentifier;
    private String targetQualifier;
    private Boolean publicAccess;
}

// entity/vo/PermissionVo.java
@Data
public class PermissionVo {
    private Long id;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    private String code;
    private String name;
    private String targetIdentifier;
    private String targetQualifier;
    private String remark;
    private Boolean publicAccess;
    private Boolean builtIn;
}

// dao/PermissionDao.java
@Mapper
public interface PermissionDao extends BaseMapper<PermissionBo> {
}

// service/PermissionService.java
public interface PermissionService extends IService<PermissionBo> {
    void createPermission(PermissionDto dto);
    void updatePermission(PermissionDto dto);
    void removePermission(Long id);
    List<PermissionVo> getPermissions(PermissionQueryDto dto);
}

// service/impl/PermissionServiceImpl.java
@Service("permissionService")
public class PermissionServiceImpl extends ServiceImpl<PermissionDao, PermissionBo>
        implements PermissionService {
    private final ApplicationEventPublisher eventPublisher;
    private final UserRoleService userRoleService;
    private final RolePermissionService rolePermissionService;
    private final I18nMessageService i18nMessageService;

    public PermissionServiceImpl(ApplicationEventPublisher eventPublisher,
                                 UserRoleService userRoleService,
                                 RolePermissionService rolePermissionService,
                                 I18nMessageService i18nMessageService) {
        this.eventPublisher = eventPublisher;
        this.userRoleService = userRoleService;
        this.rolePermissionService = rolePermissionService;
        this.i18nMessageService = i18nMessageService;
    }
}

// controller/PermissionController.java
@RestController
@RequestMapping("/authz/permission")
public class PermissionController {
    private final PermissionService permissionService;

    public PermissionController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @PostMapping("/list")
    public R<List<PermissionVo>> getPermissions(@RequestBody PermissionQueryDto dto) {
        return R.success(permissionService.getPermissions(dto));
    }

    @PostMapping("/create")
    public R<?> createPermission(@RequestBody PermissionDto dto) {
        permissionService.createPermission(dto);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> removePermission(@PathVariable("id") Long id) {
        permissionService.removePermission(id);
        return R.success();
    }
}
```

## `C02` 数据库与 JSON 共用枚举

```java
@Getter
public enum MenuType {
    CATALOG("catalog"),
    MENU("menu"),
    EMBEDDED("embedded"),
    LINK("link"),
    BUTTON("button");

    @EnumValue
    @JsonValue
    private final String value;

    MenuType(String value) {
        this.value = value;
    }

    @JsonCreator
    public static MenuType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Arrays.stream(values())
                .filter(type -> type.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported menu type: " + value));
    }
}
```

## `C03` Permission Service 完整流程

```java
@Service("permissionService")
public class PermissionServiceImpl extends ServiceImpl<PermissionDao, PermissionBo>
        implements PermissionService {
    private final ApplicationEventPublisher eventPublisher;
    private final UserRoleService userRoleService;
    private final RolePermissionService rolePermissionService;
    private final I18nMessageService i18nMessageService;

    public PermissionServiceImpl(ApplicationEventPublisher eventPublisher,
                                 UserRoleService userRoleService,
                                 RolePermissionService rolePermissionService,
                                 I18nMessageService i18nMessageService) {
        this.eventPublisher = eventPublisher;
        this.userRoleService = userRoleService;
        this.rolePermissionService = rolePermissionService;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional
    @Override
    public void createPermission(PermissionDto dto) {
        validatePermission(dto, false);
        PermissionBo bo = new PermissionBo();
        bo.setName(dto.getName());
        bo.setCode(dto.getCode());
        bo.setTargetIdentifier(dto.getTargetIdentifier());
        bo.setTargetQualifier(dto.getTargetQualifier());
        bo.setRemark(dto.getRemark());
        bo.setPublicAccess(dto.getPublicAccess());
        bo.setBuiltIn(Boolean.FALSE);
        save(bo);
        eventPublisher.publishEvent(AuthorizationEvent.of(
                AuthorizationEvent.Type.PERMISSION,
                AuthorizationEvent.Action.CREATE,
                bo.getId()));
    }

    @Transactional
    @Override
    public void updatePermission(PermissionDto dto) {
        PermissionBo bo = validatePermission(dto, true);
        bo.setName(dto.getName());
        bo.setCode(dto.getCode());
        bo.setTargetIdentifier(dto.getTargetIdentifier());
        bo.setTargetQualifier(dto.getTargetQualifier());
        bo.setRemark(dto.getRemark());
        bo.setPublicAccess(Boolean.TRUE.equals(dto.getPublicAccess()));
        updateById(bo);
        eventPublisher.publishEvent(AuthorizationEvent.of(
                AuthorizationEvent.Type.PERMISSION,
                AuthorizationEvent.Action.UPDATE,
                dto.getId()));
    }

    @Transactional
    @Override
    public void removePermission(Long id) {
        Preconditions.checkArgument(id != null,
                i18nMessageService.get("rbac.permission.selection.required"));
        PermissionBo bo = getById(id);
        Preconditions.checkCondition(bo != null,
                i18nMessageService.get("rbac.permission.notFound"));
        Preconditions.checkCondition(!Boolean.TRUE.equals(bo.getBuiltIn()),
                i18nMessageService.get("rbac.permission.builtIn.delete"));
        bo.setCode(bo.getCode() + "_del_" + id);
        updateById(bo);
        rolePermissionService.removeByPermissionId(id);
        removeById(id);
        eventPublisher.publishEvent(AuthorizationEvent.of(
                AuthorizationEvent.Type.PERMISSION,
                AuthorizationEvent.Action.DELETE,
                id));
    }

    @Override
    public List<PermissionVo> getPermissions(PermissionQueryDto dto) {
        return lambdaQuery()
                .eq(StringUtils.isNotBlank(dto.getCode()), PermissionBo::getCode, dto.getCode())
                .like(StringUtils.isNotBlank(dto.getName()), PermissionBo::getName, dto.getName())
                .eq(dto.getPublicAccess() != null,
                        PermissionBo::getPublicAccess,
                        dto.getPublicAccess())
                .list()
                .stream()
                .map(bo -> {
                    PermissionVo vo = new PermissionVo();
                    BeanUtils.copyProperties(bo, vo);
                    return vo;
                })
                .toList();
    }

    @Override
    public List<PermissionBo> getPermissions(Long userId) {
        List<Long> roleIds = userRoleService.getRoleIds(userId);
        if (CollectionUtils.isEmpty(roleIds)) {
            return List.of();
        }
        List<Long> permissionIds = rolePermissionService.getPermissionIds(roleIds);
        if (CollectionUtils.isEmpty(permissionIds)) {
            return List.of();
        }
        return listByIds(new LinkedHashSet<>(permissionIds));
    }

    private PermissionBo validatePermission(PermissionDto dto, boolean update) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("rbac.permission.information.required"));
        PermissionBo permission = null;
        if (update) {
            Preconditions.checkArgument(dto.getId() != null,
                    i18nMessageService.get("rbac.permission.selection.required"));
            permission = getById(dto.getId());
            Preconditions.checkCondition(permission != null,
                    i18nMessageService.get("rbac.permission.notFound"));
            Preconditions.checkCondition(!Boolean.TRUE.equals(permission.getBuiltIn()),
                    i18nMessageService.get("rbac.permission.builtIn.modify"));
        }

        String code = dto.getCode();
        String name = dto.getName();
        String targetIdentifier = dto.getTargetIdentifier();
        String targetQualifier = dto.getTargetQualifier();
        String remark = dto.getRemark();
        Preconditions.checkArgument(StringUtils.isNotBlank(name),
                i18nMessageService.get("rbac.permission.name.required"));
        Preconditions.checkArgument(StringUtils.isNotBlank(code),
                i18nMessageService.get("rbac.permission.code.required"));
        Preconditions.checkArgument(StringUtils.isNotBlank(targetIdentifier),
                i18nMessageService.get("rbac.permission.targetIdentifier.required"));
        Preconditions.checkArgument(code.codePointCount(0, code.length()) <= 255,
                i18nMessageService.get("rbac.permission.code.tooLong", 255));
        Preconditions.checkArgument(targetQualifier == null
                        || targetQualifier.codePointCount(0, targetQualifier.length()) <= 100,
                i18nMessageService.get("rbac.permission.targetQualifier.tooLong", 100));
        Preconditions.checkArgument(remark == null
                        || remark.codePointCount(0, remark.length()) <= 500,
                i18nMessageService.get("rbac.permission.remark.tooLong", 500));
        if (!update || !code.equals(permission.getCode())) {
            Preconditions.checkArgument(getPermissionByCode(code) == null,
                    i18nMessageService.get("rbac.permission.code.exists"));
        }
        return permission;
    }
}
```

## `C04` Role-Permission 关系完整替换

```java
@Service("rolePermissionService")
public class RolePermissionServiceImpl
        extends ServiceImpl<RolePermissionDao, RolePermissionBo>
        implements RolePermissionService {
    private final ApplicationEventPublisher eventPublisher;
    private final PermissionService permissionService;
    private final RoleService roleService;
    private final I18nMessageService i18nMessageService;

    @Transactional
    @Override
    public void saveRolePermissions(RolePermissionDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("rbac.assignment.rolePermission.required"));
        Long roleId = dto.getRoleId();
        List<Long> permissionIds = dto.getPermissionIds();
        Preconditions.checkArgument(roleId != null,
                i18nMessageService.get("rbac.role.selection.required"));
        RoleBo role = roleService.getById(roleId);
        Preconditions.checkCondition(role != null,
                i18nMessageService.get("rbac.role.notFound"));
        Preconditions.checkCondition(!Boolean.TRUE.equals(role.getBuiltIn()),
                i18nMessageService.get("rbac.role.builtIn.assignments"));
        Preconditions.checkCondition(CollectionUtils.isEmpty(permissionIds)
                        || permissionIds.stream().noneMatch(Objects::isNull),
                i18nMessageService.get("rbac.permission.notFound"));

        Set<Long> newSet = CollectionUtils.isEmpty(permissionIds)
                ? Set.of()
                : Sets.newHashSet(permissionIds);
        if (!newSet.isEmpty()) {
            List<PermissionBo> selected = permissionService.getPermissions(newSet.stream().toList());
            Preconditions.checkCondition(selected.size() == newSet.size(),
                    i18nMessageService.get("rbac.permission.notFound"));
        }

        Set<Long> oldSet = lambdaQuery()
                .select(RolePermissionBo::getPermissionId)
                .eq(RolePermissionBo::getRoleId, roleId)
                .list()
                .stream()
                .map(RolePermissionBo::getPermissionId)
                .collect(Collectors.toSet());

        Set<Long> removeSet = Sets.difference(oldSet, newSet);
        if (!removeSet.isEmpty()) {
            lambdaUpdate()
                    .eq(RolePermissionBo::getRoleId, roleId)
                    .in(RolePermissionBo::getPermissionId, removeSet)
                    .remove();
        }

        List<RolePermissionBo> additions = Sets.difference(newSet, oldSet)
                .stream()
                .map(permissionId -> {
                    RolePermissionBo bo = new RolePermissionBo();
                    bo.setRoleId(roleId);
                    bo.setPermissionId(permissionId);
                    return bo;
                })
                .toList();
        if (!additions.isEmpty()) {
            saveBatch(additions);
        }

        eventPublisher.publishEvent(AuthorizationEvent.of(
                AuthorizationEvent.Type.ROLE_PERMISSION,
                AuthorizationEvent.Action.REPLACE,
                roleId));
    }
}
```

## `C05` 自定义 Menu Mapper XML

```java
@Mapper
public interface MenuDao extends BaseMapper<MenuBo> {
    List<Long> getSubtreeIds(@Param("rootId") Long rootId,
                             @Param("deleted") boolean deleted);
}
```

```xml
<mapper namespace="com.gnilc.auth.authz.rbac.dao.MenuDao">
    <select id="getSubtreeIds" resultType="java.lang.Long">
        WITH RECURSIVE menu_subtree (id) AS (
            SELECT menu.id
            FROM az_menu AS menu
            WHERE menu.id = #{rootId}
            <if test="deleted == false">
                AND menu.del = 0
            </if>
            UNION DISTINCT
            SELECT menu.id
            FROM az_menu AS menu
            JOIN menu_subtree AS subtree ON menu.pid = subtree.id
            <if test="deleted == false">
                WHERE menu.del = 0
            </if>
        )
        SELECT id
        FROM menu_subtree
    </select>
</mapper>
```

## `C06` 事务提交后重置权限缓存

```java
@Component
public class PermissionCacheResetEventListener {
    private final PermissionCacheResetPolicy resetPolicy;
    private final PermissionCacheResetExecutor resetExecutor;
    private final Optional<PermissionCacheRedisResetTransport> redisResetTransport;

    public PermissionCacheResetEventListener(PermissionCacheResetPolicy resetPolicy,
                                             PermissionCacheResetExecutor resetExecutor,
                                             Optional<PermissionCacheRedisResetTransport> redisResetTransport) {
        this.resetPolicy = resetPolicy;
        this.resetExecutor = resetExecutor;
        this.redisResetTransport = redisResetTransport;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true)
    public void handle(AuthorizationEvent<Long> event) {
        reset(resetPolicy.commandsFor(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true)
    public void handleAll(AuthorizationEvent<Void> event) {
        reset(resetPolicy.commandsForAll(event));
    }

    private void reset(List<PermissionCacheResetCommand> commands) {
        for (PermissionCacheResetCommand command : commands) {
            resetExecutor.execute(command);
            redisResetTransport.ifPresent(transport -> transport.publish(command));
        }
    }
}
```

## `C07` Servlet RBAC 自动配置及注册

```java
@AutoConfiguration(
        before = {AuthorizationAutoConfiguration.class,
                ServletAuthorizationAutoConfiguration.class},
        after = MybatisPlusAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(SqlSessionFactory.class)
@ComponentScan(
        basePackages = "com.gnilc.auth.authz.rbac",
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ANNOTATION,
                classes = Configuration.class))
@MapperScan("com.gnilc.auth.authz.rbac.dao")
@Import({
        LongNumberJacksonConfiguration.class,
        MyMetaObjectHandler.class,
        MybatisPlusConfiguration.class,
        ServletCorsConfiguration.class,
        PermissionCacheRedisConfiguration.class,
        I18nMessageService.class
})
public class ServletRbacAuthorizationAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(PermissionCacheService.class)
    public PermissionCacheService permissionCacheService(PermissionCacheLoader cacheLoader) {
        return new LocalPermissionCacheService(cacheLoader);
    }
}
```

```text
# META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
com.gnilc.auth.authz.rbac.config.ServletRbacAuthorizationAutoConfiguration
```

## `C08` RBAC 消息资源

```properties
rbac.permission.information.required=Permission information is required.
rbac.permission.selection.required=A permission must be selected.
rbac.permission.notFound=The permission no longer exists. Refresh and try again.
rbac.permission.builtIn.modify=Built-in permissions cannot be modified.
rbac.permission.builtIn.delete=Built-in permissions cannot be deleted.
rbac.permission.name.required=Permission name is required.
rbac.permission.code.required=Permission code is required.
rbac.permission.code.tooLong=Permission code must not exceed {0} characters.
rbac.permission.code.exists=A permission with this code already exists.
```

## `C09` 隔离行为测试

```java
class PermissionCacheResetExecutorTest {
    @Test
    void routesEveryCommandType() {
        PermissionCacheService cacheService = mock(PermissionCacheService.class);
        PermissionCacheResetExecutor executor = new PermissionCacheResetExecutor(cacheService);

        executor.execute(PermissionCacheResetCommand.targetPermissions());
        executor.execute(PermissionCacheResetCommand.publicAccessPermissions());
        executor.execute(PermissionCacheResetCommand.userPermissions(5L));
        executor.execute(PermissionCacheResetCommand.all());
        executor.execute(null);

        verify(cacheService).resetTargetPermissions();
        verify(cacheService).resetPublicAccessPermissions();
        verify(cacheService).resetUserPermissions(5L);
        verify(cacheService).resetAll();
    }
}
```

## `C10` 自定义 Mapper 集成测试

```java
@SpringBootTest(classes = RbacTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = RbacContainerContextInitializer.class)
@Transactional
class MenuMapperIT {
    @Autowired
    private MenuDao menuDao;

    @Test
    void subtreeQueryIncludesLogicallyDeletedBranchesWhenRequested() {
        MenuBo root = insertMenu("Root", 0L);
        MenuBo deletedBridge = insertMenu("DeletedBridge", root.getId());
        MenuBo activeLeaf = insertMenu("ActiveLeaf", deletedBridge.getId());
        menuDao.deleteById(deletedBridge.getId());

        assertThat(menuDao.getSubtreeIds(root.getId(), true))
                .containsExactlyInAnyOrder(
                        root.getId(), deletedBridge.getId(), activeLeaf.getId());
        assertThat(menuDao.getSubtreeIds(Long.MAX_VALUE, true)).isEmpty();
    }

    @Test
    void subtreeQueryExcludesLogicallyDeletedBranchesWhenNotRequested() {
        MenuBo root = insertMenu("Root", 0L);
        MenuBo deletedBridge = insertMenu("DeletedBridge", root.getId());
        insertMenu("ActiveLeaf", deletedBridge.getId());
        menuDao.deleteById(deletedBridge.getId());

        assertThat(menuDao.getSubtreeIds(root.getId(), false))
                .containsExactly(root.getId());
    }
}
```

## `C11` Role HTTP 合同集成测试

```java
@ApiTest
@Import(RestExceptionHandlingConfiguration.class)
@ContextConfiguration(
        classes = RbacTestApplication.class,
        initializers = RbacContainerContextInitializer.class)
class RoleApiIT extends ApiTestSupport {
    @Autowired
    private RoleService roleService;

    @Test
    void roleHttpContractCreatesQueriesUpdatesAndRemoves() {
        post("/authz/role/create", createRequest)
                .body("code", equalTo(0));
        RoleBo role = roleService.getRoleByCode("auditor");

        post("/authz/role/list", queryRequest)
                .body("data[0].code", equalTo("auditor"));
        post("/authz/role/update", updateRequest)
                .body("code", equalTo(0));
        post("/authz/role/remove/" + role.getId(), Map.of())
                .body("code", equalTo(0));
        post("/authz/role/list", queryRequest)
                .body("data", empty());
    }

    private ValidatableResponse post(String path, Object body) {
        return given()
                .contentType(ContentType.JSON)
                .body(body)
                .post(path)
                .then()
                .statusCode(200);
    }
}
```

## `C12` Redis 发布订阅集成测试

```java
@SpringBootTest(classes = PermissionCacheRedisIT.RedisTestConfiguration.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = RedisContainerContextInitializer.class)
class PermissionCacheRedisIT {
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedisConnectionFactory connectionFactory;

    @BeforeEach
    void cleanRedisBeforeTest() {
        new RedisCleaner(connectionFactory).flushDatabase();
    }

    @AfterEach
    void cleanRedisAfterTest() {
        new RedisCleaner(connectionFactory).flushDatabase();
    }

    @Test
    void commandPublishedByOneNodeIsExecutedByAnotherNode() throws Exception {
        PermissionCacheResetCommand command =
                PermissionCacheResetCommand.userPermissions(77L);
        PermissionCacheResetExecutor receiverExecutor = mock(PermissionCacheResetExecutor.class);
        PermissionCacheRedisResetTransport receiver =
                new PermissionCacheRedisResetTransport(stringRedisTemplate, receiverExecutor);
        PermissionCacheRedisResetTransport publisher =
                new PermissionCacheRedisResetTransport(
                        stringRedisTemplate, mock(PermissionCacheResetExecutor.class));
        RedisMessageListenerContainer listener = new RedisMessageListenerContainer();
        listener.setConnectionFactory(connectionFactory);
        listener.addMessageListener(receiver,
                new ChannelTopic(PermissionCacheRedisResetTransport.RESET_CHANNEL));
        listener.afterPropertiesSet();
        listener.start();
        try {
            await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                publisher.publish(command);
                verify(receiverExecutor, atLeastOnce()).execute(command);
            });
        } finally {
            listener.stop();
            listener.destroy();
        }
    }
}
```

## `C13` Permission 资源校验回归测试

```java
class PermissionServiceImplTest extends RbacMessageTestSupport {
    @ParameterizedTest
    @MethodSource("permissionRequiredFields")
    void createPermissionRejectsWhitespaceOnlyRequiredFields(String field, String message) {
        PermissionFixture fixture = permissionFixture();
        PermissionDto dto = validPermission();
        setField(dto, field, "   ");

        assertThatThrownBy(() -> fixture.service().createPermission(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage(message);
        verify(fixture.service(), never()).save(any(PermissionBo.class));
        verify(fixture.service(), never()).updateById(any(PermissionBo.class));
        verifyNoInteractions(fixture.publisher());
    }

    @ParameterizedTest
    @MethodSource("permissionLengthBoundaries")
    void createPermissionAcceptsExactBusinessLimits(
            String field, int maximum, String character, String ignoredMessage) {
        PermissionFixture fixture = permissionFixture();
        PermissionDto dto = validPermission();
        setField(dto, field, character.repeat(maximum));

        fixture.service().createPermission(dto);

        verify(fixture.service()).save(any(PermissionBo.class));
        verify(fixture.publisher()).publishEvent(any(AuthorizationEvent.class));
    }

    @ParameterizedTest
    @MethodSource("permissionLengthBoundaries")
    void createPermissionRejectsFieldsBeyondBusinessLimits(
            String field, int maximum, String character, String message) {
        PermissionFixture fixture = permissionFixture();
        PermissionDto dto = validPermission();
        setField(dto, field, character.repeat(maximum + 1));

        assertThatThrownBy(() -> fixture.service().createPermission(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage(message);
        verify(fixture.service(), never()).save(any(PermissionBo.class));
        verifyNoInteractions(fixture.publisher());
    }

    @Test
    void updateAndRemoveRejectBuiltInPermissions() {
        PermissionBo builtIn = permission(1L, true);
        PermissionServiceImpl service = serviceReturning(builtIn);

        assertThatThrownBy(() -> service.updatePermission(updateDto(1L)))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Built-in permissions cannot be modified.");
        assertThatThrownBy(() -> service.removePermission(1L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Built-in permissions cannot be deleted.");
    }

    @Test
    void removePermissionClearsRoleBindings() {
        PermissionBo permission = permission(2L, false);
        permission.setCode("permission-code");
        PermissionServiceImpl service = serviceReturning(permission);

        service.removePermission(2L);

        assertThat(permission.getCode()).isEqualTo("permission-code_del_2");
        verify(rolePermissionService).removeByPermissionId(2L);
        verify(service).removeById(2L);
    }

    private static Stream<Arguments> permissionLengthBoundaries() {
        return Stream.of(
                Arguments.of("code", 255, "p", "..."),
                Arguments.of("name", 255, "\uD83D\uDE00", "..."),
                Arguments.of("targetIdentifier", 500, "t", "..."),
                Arguments.of("targetQualifier", 100, "q", "..."),
                Arguments.of("remark", 500, "m", "..."));
    }
}
```

## `C14` 分页 Controller 与 Page DTO

```java
@EqualsAndHashCode(callSuper = true)
@Data
public class RolePageDto extends PageParams {
    private String code;
    private String name;
}

@RestController
@RequestMapping("/authz/role")
public class RoleController {
    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @PostMapping("/page")
    public R<PageResult<RoleVo>> getRolePage(@RequestBody RolePageDto dto) {
        return R.success(roleService.getRolePage(dto));
    }

    @PostMapping("/list")
    public R<List<RoleVo>> getRoles(@RequestBody RoleQueryDto dto) {
        return R.success(roleService.getRoles(dto));
    }

    @PostMapping("/create")
    public R<?> createRole(@RequestBody RoleDto dto) {
        roleService.createRole(dto);
        return R.success();
    }

    @PostMapping("/update")
    public R<?> updateRole(@RequestBody RoleDto dto) {
        roleService.updateRole(dto);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> removeRole(@PathVariable("id") Long id) {
        roleService.removeRole(id);
        return R.success();
    }
}
```
