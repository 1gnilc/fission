package com.gnilc.fission.content.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 在调用方事务内锁定内容约束记录，使跨行数量限制的检查与写入串行执行。 */
@Component
public class TransactionScopedContentLock {
    public static final String BANNER_ENABLE = "BANNER_ENABLE";
    private final JdbcTemplate jdbc;

    public TransactionScopedContentLock(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 锁定已初始化的约束行直到调用方事务结束；调用方须已有事务，缺失锁记录视为配置故障。 */
    public void acquire(String name) {
        jdbc.queryForObject(
                "SELECT name FROM nv_content_lock WHERE name = ? FOR UPDATE",
                String.class,
                name);
    }
}
