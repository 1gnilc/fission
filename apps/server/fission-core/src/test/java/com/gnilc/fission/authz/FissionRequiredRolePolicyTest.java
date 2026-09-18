package com.gnilc.fission.authz;

import com.gnilc.auth.authz.rbac.dao.RoleDao;
import com.gnilc.auth.authz.rbac.entity.bo.RoleBo;
import com.gnilc.fission.admin.dao.AdminDao;
import com.gnilc.fission.customer.dao.CustomerDao;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 隔离身份和角色查询，验证基础角色只受对应身份保护，其他角色或不存在的身份不被误判为必需。 */
class FissionRequiredRolePolicyTest {
    private final AdminDao admins = mock(AdminDao.class);
    private final CustomerDao customers = mock(CustomerDao.class);
    private final RoleDao roles = mock(RoleDao.class);
    private final FissionRequiredRolePolicy policy =
            new FissionRequiredRolePolicy(admins, customers, roles);

    @Test
    void adminAndCustomerBaselineRolesAreRequiredForTheirOwnIdentities() {
        when(roles.selectById(11L)).thenReturn(role("admin"));
        when(roles.selectById(12L)).thenReturn(role("customer"));
        when(admins.selectCount(any())).thenReturn(1L);
        when(customers.selectCount(any())).thenReturn(1L);

        assertThat(policy.isRequired(7L, 11L)).isTrue();
        assertThat(policy.isRequired(8L, 12L)).isTrue();
    }

    @Test
    void otherRolesAndUnrelatedIdentitiesAreNotRequired() {
        when(roles.selectById(11L)).thenReturn(role("admin"));
        when(roles.selectById(12L)).thenReturn(role("customer"));
        when(roles.selectById(13L)).thenReturn(role("manager"));

        assertThat(policy.isRequired(7L, 11L)).isFalse();
        assertThat(policy.isRequired(8L, 12L)).isFalse();
        assertThat(policy.isRequired(7L, 13L)).isFalse();
        assertThat(policy.isRequired(7L, 99L)).isFalse();
    }

    private RoleBo role(String code) {
        RoleBo role = new RoleBo();
        role.setCode(code);
        return role;
    }
}
