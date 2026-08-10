# 03. 命名规范

## 通用形式

`NAM-001 MUST` 包名使用全小写；类型使用 UpperCamelCase；方法、字段、参数和局部变量使用 lowerCamelCase；常量和枚举常量使用 UPPER_SNAKE_CASE。

`NAM-002 MUST` 名称表达领域责任或行为，不得描述偶发实现细节。例如使用 `PermissionService`，不使用 `PermissionMybatisService`。

`NAM-003 MUST` 缩写只在目标项目已经确定规范形式时使用。缩写在复合名称中按普通单词处理，例如 `userId`、`apiClient`，不使用 `userID`、`APIClient`。

`NAM-004 MUST` 同一概念必须沿用领域词汇表中的规范名称。不得在不同层分别使用同义词。

## 类型命名

`NAM-005 MUST` Spring MVC 控制器命名为 `<Resource>Controller`，Service 接口命名为 `<Resource>Service`，默认实现命名为 `<Resource>ServiceImpl`。

`NAM-006 MUST` MyBatis Mapper 接口使用单数资源名 `<Resource>Dao`。不得在同一项目混用 `Dao`、`Mapper`、复数 DAO 等命名。

`NAM-007 MUST` 持久化模型命名为 `<Resource>Bo`，资源输入模型命名为 `<Resource>Dto`，输出模型命名为 `<Resource>Vo`。新增和完整更新共用 `<Resource>Dto`，不得使用 `Create<Resource>Dto` 或 `Update<Resource>Dto` 将资源输入模型固化为单一操作。

`NAM-008 MUST` 查询条件使用 `<Resource>QueryDto`，分页查询使用 `<Resource>PageDto`。只有查询、分页、补丁或关系分配等具有独立协议语义的输入才使用对应的语义后缀或规范名称。

`NAM-009 MUST` 枚举名称使用被分类概念的单数形式，例如 `MenuType`。不得添加无意义的 `Enum` 后缀。

`NAM-010 MUST` 事件名称使用已发生的领域变化或清晰事件概念，例如 `ResourceChangedEvent`。命令和事件不得共用含糊名称。

`NAM-011 MUST` 配置属性类使用 `<Capability>Properties`，Spring 配置类使用 `<Capability>Configuration`，自动配置使用 `<Capability>AutoConfiguration`。

## 方法命名

`NAM-012 MUST` 写操作使用明确动词：`create`、`update`、`remove`、`replace`、`bind`、`unbind`、`publish`、`reset`。不得使用无法说明行为的 `doIt`、`processData`。

`NAM-013 MUST` `find` 表示结果可以不存在；`getRequired` 表示不存在时失败；`list` 表示返回集合且无结果时返回空集合。不得让同一个 `get` 在不同 Service 中同时表示这三种合同。

`NAM-014 MUST` 校验方法使用 `validate`，解析使用 `parse`，跨源决策使用 `resolve`，外部或缓存加载使用 `load`，布尔判断使用 `is`、`has`、`can` 或 `supports`。

`NAM-015 MUST` 批量方法和集合返回方法使用复数名词，例如 `getMenus`、`removeByRoleIds`。单个资源方法使用单数名词。

`NAM-016 MUST` 完整替换集合关系的方法使用 `replace` 或文档明确的 `saveAssignments`，不得命名为 `update` 却执行不透明的增删合并。

## 字段、参数和常量

`NAM-017 MUST` 标识字段使用 `<resource>Id`；集合使用 `<resource>Ids`；不得使用 `idList`、`idsList` 或缺少资源语义的 `ids` 作为公共参数。

`NAM-018 MUST` 集合字段使用复数名词，Map 使用 `<value>By<key>` 形式，例如 `roleById`、`permissionsByUserId`。

`NAM-019 MUST` 布尔字段使用肯定语义，例如 `enabled`、`builtIn`、`publicAccess`。避免 `notDisabled` 等双重否定。

`NAM-020 MUST` 方法参数使用领域名称，不使用 `obj`、`data`、`param`、`info` 等无类型语义名称。单一 DTO 参数在局部上下文明确时可以命名为 `dto`。

`NAM-021 MUST` 常量名称表达业务或协议含义，值本身不得成为名称，例如使用 `MAX_PAGE_SIZE`，不使用 `TWO_HUNDRED`。

`NAM-022 MUST` Spring Bean 默认使用类型推导名称。只有存在同类型多实现、协议约定或兼容要求时才显式指定 Bean 名称。

`NAM-023 SHOULD` `Web*` 用于功能性的 Web 入口和配置；只有类型直接依赖 Jakarta Servlet API 时才使用 `Servlet*`。
