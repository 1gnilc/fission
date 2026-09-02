package com.gnilc.fission.authz;

import com.gnilc.auth.authz.rbac.entity.dto.UserRoleDto;
import com.gnilc.auth.authz.rbac.service.UserRoleService;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.fission.customer.support.CustomerApiTestConfiguration;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.cleanup.BaselineDataSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Import(CustomerApiTestConfiguration.class)
@Transactional
class RequiredRoleAssignmentIT {
    @Autowired private BaselineDataSeeder baseline;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRoleService userRoleService;

    @BeforeEach
    void restoreBaseline() {
        baseline.seed();
    }

    @Test
    void roleAssignmentCannotRemoveAdminOrCustomerBaselineRoles() {
        Long adminUserId = jdbc.queryForObject(
                "select user_id from sys_admin where username = 'admin' and del = 0", Long.class);
        Long customerUserId = jdbc.queryForObject(
                """
                select user_id
                  from nv_customer
                 where dial_code = '234' and phone = '8031234567' and del = 0
                """, Long.class);
        Long adminRoleId = roleId("admin");
        Long customerRoleId = roleId("customer");

        assertThatThrownBy(() -> userRoleService.unbindRole(adminUserId, adminRoleId))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The required baseline role cannot be removed.");
        assertThatThrownBy(() -> userRoleService.unbindRole(customerUserId, customerRoleId))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The required baseline role cannot be removed.");

        UserRoleDto assignment = new UserRoleDto();
        assignment.setUserId(customerUserId);
        assignment.setRoleIds(List.of());
        assertThatThrownBy(() -> userRoleService.updateUserRole(assignment))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The required baseline role cannot be removed.");
    }

    private Long roleId(String code) {
        return jdbc.queryForObject(
                "select id from az_role where code = ? and del = 0", Long.class, code);
    }
}
