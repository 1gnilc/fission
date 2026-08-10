# 完整模块：持久化

## DAO

```java
@Mapper
public interface CatalogItemDao extends BaseMapper<CatalogItemBo> {
    List<Long> getDescendantIds(@Param("rootId") Long rootId);
}
```

## Mapper XML

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
        "https://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.example.catalog.dao.CatalogItemDao">
    <select id="getDescendantIds" resultType="java.lang.Long">
        WITH RECURSIVE item_tree (id) AS (
            SELECT item.id
              FROM catalog_item AS item
             WHERE item.id = #{rootId}
            UNION DISTINCT
            SELECT child.id
              FROM catalog_item AS child
              JOIN item_tree AS parent ON child.parent_id = parent.id
        )
        SELECT id
          FROM item_tree
    </select>
</mapper>
```

自定义 SQL 不写在 `@Select` 注解或 Java 字符串中，遵循 `PER-003`、`PER-004`。

## DDL

```sql
CREATE TABLE IF NOT EXISTS catalog_item (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '目录条目的稳定主键',
    deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_time DATETIME(6) NOT NULL COMMENT 'UTC 创建时刻',
    update_time DATETIME(6) NOT NULL COMMENT 'UTC 最后修改时刻',
    code VARCHAR(160) NOT NULL COMMENT '目录条目的唯一业务编码',
    name VARCHAR(320) NOT NULL COMMENT '目录条目的显示名称',
    status VARCHAR(32) NOT NULL COMMENT '目录条目的稳定状态值',
    description VARCHAR(560) NULL COMMENT '目录条目的可选说明',
    PRIMARY KEY (id),
    UNIQUE KEY uk_catalog_item_code (code)
) COMMENT='目录条目';
```

数据库容量大于业务校验上限，为逻辑删除释放唯一编码的后缀留出空间，遵循 `PER-010`、`PER-014`。真实项目应使用统一迁移工具管理 DDL。
