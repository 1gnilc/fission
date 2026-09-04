package com.gnilc.fission.admin.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

public final class AdminRoleCatalogTestSupport {
    private AdminRoleCatalogTestSupport() {
    }

    public static List<String> activeBuiltInCatalog(JdbcTemplate jdbc) {
        return jdbc.queryForList("""
                SELECT catalog_entry
                  FROM (
                       SELECT CONCAT(
                                  'R|', role.code, '|', role.name, '|', role.remark
                              ) AS catalog_entry
                         FROM az_role role
                        WHERE role.del = 0
                          AND role.built_in = 1
                       UNION ALL
                       SELECT CONCAT('P|', role.code, '|', permission.code)
                         FROM az_role role
                         JOIN az_role_permission binding
                           ON binding.role_id = role.id
                          AND binding.del = 0
                         JOIN az_permission permission
                           ON permission.id = binding.permission_id
                          AND permission.del = 0
                        WHERE role.del = 0
                          AND role.built_in = 1
                       UNION ALL
                       SELECT CONCAT('M|', role.code, '|', menu.name)
                         FROM az_role role
                         JOIN az_role_menu binding
                           ON binding.role_id = role.id
                          AND binding.del = 0
                         JOIN az_menu menu
                           ON menu.id = binding.menu_id
                          AND menu.del = 0
                        WHERE role.del = 0
                          AND role.built_in = 1
                  ) catalog
                 ORDER BY catalog_entry
                """, String.class);
    }
}
