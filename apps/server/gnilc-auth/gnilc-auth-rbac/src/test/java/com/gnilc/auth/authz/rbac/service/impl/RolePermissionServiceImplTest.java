package com.gnilc.auth.authz.rbac.service.impl;

import com.gnilc.auth.authz.rbac.entity.bo.PermissionBo;
import com.gnilc.auth.authz.rbac.entity.bo.RoleBo;
import com.gnilc.auth.authz.rbac.entity.dto.RolePermissionDto;
import com.gnilc.auth.authz.rbac.service.PermissionService;
import com.gnilc.auth.authz.rbac.service.RoleService;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RolePermissionServiceImplTest extends RbacMessageTestSupport {
    @Test
    void saveRolePermissionsRejectsMissingAssignmentWithTheDefaultLocale() {
        RolePermissionServiceImpl rolePermissionService = new RolePermissionServiceImpl(
                mock(ApplicationEventPublisher.class),
                mock(PermissionService.class),
                mock(RoleService.class),
                messages());

        assertThatThrownBy(() -> rolePermissionService.saveRolePermissions(null))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Role permission assignment information is required.");
    }

    @Test
    void saveRolePermissionsRejectsBuiltInRolesBeforeReadingBindings() {
        RoleService roleService = mock(RoleService.class);
        RolePermissionServiceImpl rolePermissionService = new RolePermissionServiceImpl(
                mock(ApplicationEventPublisher.class),
                mock(PermissionService.class),
                roleService,
                messages());
        RoleBo builtIn = new RoleBo();
        builtIn.setId(7L);
        builtIn.setBuiltIn(true);
        when(roleService.getById(7L)).thenReturn(builtIn);
        RolePermissionDto dto = new RolePermissionDto();
        dto.setRoleId(7L);

        assertThatThrownBy(() -> rolePermissionService.saveRolePermissions(dto))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Built-in role permissions and menus cannot be modified.");
        verify(roleService).getById(7L);
        verify(roleService, never()).updateById(builtIn);
    }

    @Test
    void saveRolePermissionsRejectsPermissionsThatNoLongerExist() {
        PermissionService permissionService = mock(PermissionService.class);
        RoleService roleService = mock(RoleService.class);
        RoleBo role = new RoleBo();
        role.setBuiltIn(false);
        when(roleService.getById(7L)).thenReturn(role);
        PermissionBo existing = new PermissionBo();
        existing.setId(11L);
        when(permissionService.getPermissions(anyList())).thenReturn(java.util.List.of(existing));
        RolePermissionServiceImpl rolePermissionService = new RolePermissionServiceImpl(
                mock(ApplicationEventPublisher.class),
                permissionService,
                roleService,
                messages());
        RolePermissionDto dto = new RolePermissionDto();
        dto.setRoleId(7L);
        dto.setPermissionIds(java.util.List.of(11L, 12L));

        assertThatThrownBy(() -> rolePermissionService.saveRolePermissions(dto))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The permission no longer exists. Refresh and try again.");
    }
}
