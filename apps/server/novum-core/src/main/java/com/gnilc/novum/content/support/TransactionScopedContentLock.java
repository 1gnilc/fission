package com.gnilc.novum.content.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Serializes database invariants that span multiple Content rows. */
@Component
public class TransactionScopedContentLock {
    public static final String BANNER_ENABLE = "BANNER_ENABLE";
    public static final String ANNOUNCEMENT_ENABLE = "ANNOUNCEMENT_ENABLE";

    private final JdbcTemplate jdbc;

    public TransactionScopedContentLock(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void acquire(String name) {
        jdbc.queryForObject(
                "SELECT name FROM nv_content_lock WHERE name = ? FOR UPDATE",
                String.class,
                name);
    }
}
