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

class FissionRequiredRolePolicyTest {
    private final AdminDao adminDao = mock(AdminDao.class);
    private final CustomerDao customerDao = mock(CustomerDao.class);
    private final RoleDao roleDao = mock(RoleDao.class);
    private final FissionRequiredRolePolicy policy =
            new FissionRequiredRolePolicy(adminDao, customerDao, roleDao);

    @Test
    void adminAndCustomerBaselineRolesAreRequiredForTheirOwnIdentities() {
        when(roleDao.selectById(11L)).thenReturn(role("admin"));
        when(roleDao.selectById(12L)).thenReturn(role("customer"));
        when(adminDao.selectCount(any())).thenReturn(1L);
        when(customerDao.selectCount(any())).thenReturn(1L);

        assertThat(policy.isRequired(7L, 11L)).isTrue();
        assertThat(policy.isRequired(8L, 12L)).isTrue();
    }

    @Test
    void otherRolesAndUnrelatedIdentitiesAreNotRequired() {
        when(roleDao.selectById(11L)).thenReturn(role("admin"));
        when(roleDao.selectById(12L)).thenReturn(role("customer"));
        when(roleDao.selectById(13L)).thenReturn(role("manager"));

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
