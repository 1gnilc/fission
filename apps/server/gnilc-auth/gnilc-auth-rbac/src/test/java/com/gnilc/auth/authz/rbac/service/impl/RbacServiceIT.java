package com.gnilc.auth.authz.rbac.service.impl;

import com.gnilc.auth.authz.provider.Permission;
import com.gnilc.auth.authz.rbac.entity.bo.MenuBo;
import com.gnilc.auth.authz.rbac.entity.bo.PermissionBo;
import com.gnilc.auth.authz.rbac.entity.bo.RoleBo;
import com.gnilc.auth.authz.rbac.entity.dto.MenuDto;
import com.gnilc.auth.authz.rbac.entity.dto.PermissionDto;
import com.gnilc.auth.authz.rbac.entity.dto.PermissionQueryDto;
import com.gnilc.auth.authz.rbac.entity.dto.RoleDto;
import com.gnilc.auth.authz.rbac.entity.dto.RoleMenuDto;
import com.gnilc.auth.authz.rbac.entity.dto.RolePermissionDto;
import com.gnilc.auth.authz.rbac.entity.dto.UserRoleDto;
import com.gnilc.auth.authz.rbac.entity.enums.MenuType;
import com.gnilc.auth.authz.rbac.entity.vo.MenuRouteVo;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.auth.authz.rbac.provider.TargetPermission;
import com.gnilc.auth.authz.rbac.provider.cache.DatabasePermissionCacheLoader;
import com.gnilc.auth.authz.rbac.service.MenuService;
import com.gnilc.auth.authz.rbac.service.PermissionService;
import com.gnilc.auth.authz.rbac.service.RoleMenuService;
import com.gnilc.auth.authz.rbac.service.RolePermissionService;
import com.gnilc.auth.authz.rbac.service.RoleService;
import com.gnilc.auth.authz.rbac.service.UserRoleService;
import com.gnilc.auth.authz.rbac.service.UserService;
import com.gnilc.auth.authz.rbac.support.RbacTestApplication;
import com.gnilc.auth.authz.rbac.support.RbacContainerContextInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = RbacTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = RbacContainerContextInitializer.class)
@Transactional
class RbacServiceIT {
    @Autowired private RoleService roleService;
    @Autowired private PermissionService permissionService;
    @Autowired private UserService userService;
    @Autowired private UserRoleService userRoleService;
    @Autowired private RolePermissionService rolePermissionService;
    @Autowired private MenuService menuService;
    @Autowired private RoleMenuService roleMenuService;
    @Autowired private DatabasePermissionCacheLoader cacheLoader;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void roleLifecycleEnforcesUniqueCodesAndProtectsBuiltInRoles() {
        RoleDto create = role("support", "Support");
        create.setRemark("Temporary remark");
        roleService.createRole(create);
        RoleBo role = roleService.getRoleByCode("support");

        assertThat(role).isNotNull();
        assertThat(role.getBuiltIn()).isFalse();
        assertThatThrownBy(() -> roleService.createRole(role("support", "Duplicate")))
                .isInstanceOf(InvalidArgumentException.class);

        RoleDto update = role("support-v2", "Support v2");
        update.setId(role.getId());
        roleService.updateRole(update);
        assertThat(roleService.getRoleByCode("support-v2").getName()).isEqualTo("Support v2");
        assertThat(roleService.getRoleByCode("support-v2").getRemark()).isNull();

        RoleBo builtInRole = new RoleBo();
        builtInRole.setCode("built-in");
        builtInRole.setName("Built in");
        builtInRole.setBuiltIn(true);
        roleService.save(builtInRole);
        assertThatThrownBy(() -> {
            RoleDto builtIn = role("built-in", "changed");
            builtIn.setId(builtInRole.getId());
            roleService.updateRole(builtIn);
        }).isInstanceOf(IllegalConditionException.class);

        roleService.removeRole(role.getId());
        assertThat(roleService.getById(role.getId())).isNull();
        assertThat(jdbc.queryForObject(
                "select code from az_role where id = ?", String.class, role.getId()))
                .isEqualTo("support-v2_del_" + role.getId());

        roleService.createRole(role("support-v2", "Replacement support"));
        assertThat(roleService.getRoleByCode("support-v2").getId()).isNotEqualTo(role.getId());
    }

    @Test
    void permissionLifecycleSupportsFilteringAndLogicalRemoval() {
        PermissionDto create = permission("invoice:read", "Read invoices", "/invoices/**", false);
        create.setTargetQualifier("GET");
        create.setRemark("Temporary remark");
        permissionService.createPermission(create);
        PermissionBo stored = permissionService.getPermissionByCode("invoice:read");

        PermissionQueryDto query = new PermissionQueryDto();
        query.setTargetIdentifier("invoice");
        assertThat(permissionService.getPermissions(query))
                .extracting(com.gnilc.auth.authz.rbac.entity.vo.PermissionVo::getCode)
                .contains("invoice:read");

        PermissionDto update = permission("invoice:view", "View invoices", "/invoices/**", true);
        update.setId(stored.getId());
        permissionService.updatePermission(update);
        assertThat(permissionService.getPermissionByCode("invoice:view").getPublicAccess()).isTrue();
        assertThat(permissionService.getPermissionByCode("invoice:view").getTargetQualifier()).isNull();
        assertThat(permissionService.getPermissionByCode("invoice:view").getRemark()).isNull();

        permissionService.removePermission(stored.getId());
        assertThat(permissionService.getById(stored.getId())).isNull();
        assertThat(jdbc.queryForObject(
                "select code from az_permission where id = ?", String.class, stored.getId()))
                .isEqualTo("invoice:view_del_" + stored.getId());

        permissionService.createPermission(permission(
                "invoice:view", "Replacement invoice view", "/invoices/**", false));
        assertThat(permissionService.getPermissionByCode("invoice:view").getId())
                .isNotEqualTo(stored.getId());
    }

    @Test
    void relationshipServicesReplaceBindingsAndExposeUserReadModels() {
        roleService.createRole(role("analyst", "Analyst"));
        RoleBo analyst = roleService.getRoleByCode("analyst");
        permissionService.createPermission(permission("report:read", "Read reports", "/reports/**", false));
        PermissionBo report = permissionService.getPermissionByCode("report:read");
        Long userId = userService.createUser();

        UserRoleDto userRole = new UserRoleDto();
        userRole.setUserId(userId);
        userRole.setRoleIds(List.of(analyst.getId(), analyst.getId()));
        userRoleService.updateUserRole(userRole);
        RolePermissionDto rolePermission = new RolePermissionDto();
        rolePermission.setRoleId(analyst.getId());
        rolePermission.setPermissionIds(List.of(report.getId()));
        rolePermissionService.saveRolePermissions(rolePermission);

        assertThat(userService.checkRole(userId, "analyst")).isTrue();
        assertThat(userService.getRoles(userId)).extracting(RoleBo::getCode).containsExactly("analyst");
        assertThat(userService.getPermissions(userId)).extracting(PermissionBo::getCode)
                .containsExactly("report:read");

        assertThat(cacheLoader.loadUserPermissions(userId))
                .containsExactly(new Permission("report:read"));
        assertThat(cacheLoader.loadTargetPermissions())
                .contains(new TargetPermission(
                        "/reports/**", null, "report:read"));

        userRole.setRoleIds(List.of());
        userRoleService.updateUserRole(userRole);
        assertThat(userService.getRoles(userId)).isEmpty();
    }

    @Test
    void targetPermissionLoaderPreservesQualifier() {
        PermissionDto permission = permission(
                "report:create", "Create reports", "/reports", false);
        permission.setTargetQualifier("POST");
        permissionService.createPermission(permission);

        assertThat(cacheLoader.loadTargetPermissions())
                .contains(new TargetPermission(
                        "/reports", "POST", "report:create"));
    }

    @Test
    void roleRemovalClearsAllBindingsAndUserGrants() {
        roleService.createRole(role("temporary-operator", "Temporary operator"));
        RoleBo role = roleService.getRoleByCode("temporary-operator");
        permissionService.createPermission(permission(
                "temporary:operate", "Temporary operation", "/temporary/**", false));
        PermissionBo permission = permissionService.getPermissionByCode("temporary:operate");
        MenuDto menuDto = menu("temporary", "Temporary", "/temporary", MenuType.CATALOG, 0L, 10);
        menuService.createMenu(menuDto);
        MenuBo menu = menuService.getMenuByPath("/temporary");
        Long userId = userService.createUser();

        UserRoleDto userRole = new UserRoleDto();
        userRole.setUserId(userId);
        userRole.setRoleIds(List.of(role.getId()));
        userRoleService.updateUserRole(userRole);
        RolePermissionDto rolePermission = new RolePermissionDto();
        rolePermission.setRoleId(role.getId());
        rolePermission.setPermissionIds(List.of(permission.getId()));
        rolePermissionService.saveRolePermissions(rolePermission);
        RoleMenuDto roleMenu = new RoleMenuDto();
        roleMenu.setRoleId(role.getId());
        roleMenu.setMenuIds(List.of(menu.getId()));
        roleMenuService.saveRoleMenus(roleMenu);

        roleService.removeRole(role.getId());

        assertThat(userRoleService.getRoleIds(userId)).isEmpty();
        assertThat(rolePermissionService.getPermissionIds(role.getId())).isEmpty();
        assertThat(roleMenuService.getMenuIds(role.getId())).isEmpty();
        assertThat(userService.getPermissions(userId)).isEmpty();
        assertThat(userService.getMenus(userId)).isEmpty();
    }

    @Test
    void permissionRemovalClearsRoleBindingsAndUserGrants() {
        roleService.createRole(role("permission-owner", "Permission owner"));
        RoleBo role = roleService.getRoleByCode("permission-owner");
        permissionService.createPermission(permission(
                "temporary:read", "Read temporary data", "/temporary/**", false));
        PermissionBo permission = permissionService.getPermissionByCode("temporary:read");
        Long userId = userService.createUser();
        UserRoleDto userRole = new UserRoleDto();
        userRole.setUserId(userId);
        userRole.setRoleIds(List.of(role.getId()));
        userRoleService.updateUserRole(userRole);
        RolePermissionDto rolePermission = new RolePermissionDto();
        rolePermission.setRoleId(role.getId());
        rolePermission.setPermissionIds(List.of(permission.getId()));
        rolePermissionService.saveRolePermissions(rolePermission);

        permissionService.removePermission(permission.getId());

        assertThat(rolePermissionService.getPermissionIds(role.getId())).isEmpty();
        assertThat(userService.getPermissions(userId)).isEmpty();
    }

    @Test
    void relationshipServicesHidePhysicalDuplicatesAndStillReplaceSets() {
        roleService.createRole(role("duplicate-relations", "Duplicate relations"));
        RoleBo role = roleService.getRoleByCode("duplicate-relations");
        permissionService.createPermission(permission(
                "duplicates:read", "Read duplicates", "/duplicates/**", false));
        PermissionBo permission = permissionService.getPermissionByCode("duplicates:read");
        MenuDto menuDto = menu("duplicates", "Duplicates", "/duplicates", MenuType.MENU, 0L, 10);
        menuDto.setComponent("views/duplicates");
        menuService.createMenu(menuDto);
        MenuBo menu = menuService.getMenuByPath("/duplicates");
        Long userId = userService.createUser();

        UserRoleDto userRole = new UserRoleDto();
        userRole.setUserId(userId);
        userRole.setRoleIds(List.of(role.getId()));
        userRoleService.updateUserRole(userRole);
        RolePermissionDto rolePermission = new RolePermissionDto();
        rolePermission.setRoleId(role.getId());
        rolePermission.setPermissionIds(List.of(permission.getId()));
        rolePermissionService.saveRolePermissions(rolePermission);
        RoleMenuDto roleMenu = new RoleMenuDto();
        roleMenu.setRoleId(role.getId());
        roleMenu.setMenuIds(List.of(menu.getId()));
        roleMenuService.saveRoleMenus(roleMenu);

        jdbc.update("""
                insert into az_user_role (del, create_time, user_id, role_id)
                values (0, now(), ?, ?)
                """, userId, role.getId());
        jdbc.update("""
                insert into az_role_permission (del, create_time, role_id, permission_id)
                values (0, now(), ?, ?)
                """, role.getId(), permission.getId());
        jdbc.update("""
                insert into az_role_menu (del, create_time, role_id, menu_id)
                values (0, now(), ?, ?)
                """, role.getId(), menu.getId());

        assertThat(activeRelationCount("az_user_role", "user_id", userId)).isEqualTo(2);
        assertThat(activeRelationCount("az_role_permission", "role_id", role.getId())).isEqualTo(2);
        assertThat(activeRelationCount("az_role_menu", "role_id", role.getId())).isEqualTo(2);
        assertThat(userRoleService.getRoleIds(userId)).containsExactly(role.getId());
        assertThat(userRoleService.getUserIds(role.getId())).containsExactly(userId);
        assertThat(rolePermissionService.getPermissionIds(role.getId())).containsExactly(permission.getId());
        assertThat(rolePermissionService.getRoleIds(permission.getId())).containsExactly(role.getId());
        assertThat(roleMenuService.getMenuIds(role.getId())).containsExactly(menu.getId());
        assertThat(userService.getRoles(userId)).extracting(RoleBo::getCode)
                .containsExactly("duplicate-relations");
        assertThat(userService.getPermissions(userId)).extracting(PermissionBo::getCode)
                .containsExactly("duplicates:read");
        assertThat(userService.getMenus(userId)).extracting(MenuBo::getName)
                .containsExactly("duplicates");

        userRoleService.updateUserRole(userRole);
        rolePermissionService.saveRolePermissions(rolePermission);
        roleMenuService.saveRoleMenus(roleMenu);
        assertThat(activeRelationCount("az_user_role", "user_id", userId)).isEqualTo(2);
        assertThat(activeRelationCount("az_role_permission", "role_id", role.getId())).isEqualTo(2);
        assertThat(activeRelationCount("az_role_menu", "role_id", role.getId())).isEqualTo(2);
        assertThat(userRoleService.getRoleIds(userId)).containsExactly(role.getId());
        assertThat(rolePermissionService.getPermissionIds(role.getId())).containsExactly(permission.getId());
        assertThat(roleMenuService.getMenuIds(role.getId())).containsExactly(menu.getId());

        userRole.setRoleIds(List.of());
        userRoleService.updateUserRole(userRole);
        rolePermission.setPermissionIds(List.of());
        rolePermissionService.saveRolePermissions(rolePermission);
        roleMenu.setMenuIds(List.of());
        roleMenuService.saveRoleMenus(roleMenu);
        assertThat(userRoleService.getRoleIds(userId)).isEmpty();
        assertThat(rolePermissionService.getPermissionIds(role.getId())).isEmpty();
        assertThat(roleMenuService.getMenuIds(role.getId())).isEmpty();

        userRole.setRoleIds(List.of(role.getId()));
        userRoleService.updateUserRole(userRole);
        rolePermission.setPermissionIds(List.of(permission.getId()));
        rolePermissionService.saveRolePermissions(rolePermission);
        roleMenu.setMenuIds(List.of(menu.getId()));
        roleMenuService.saveRoleMenus(roleMenu);
        assertThat(userRoleService.getRoleIds(userId)).containsExactly(role.getId());
        assertThat(rolePermissionService.getPermissionIds(role.getId())).containsExactly(permission.getId());
        assertThat(roleMenuService.getMenuIds(role.getId())).containsExactly(menu.getId());
    }

    @ParameterizedTest(name = "{0} parent -> {2}, accepted: {3}")
    @MethodSource("menuParentChildCases")
    void menuHierarchyEnforcesEveryParentChildTypeCombination(
            String parentLabel,
            MenuType parentType,
            MenuType childType,
            boolean accepted) {
        long parentId = createMatrixParent(parentType);
        MenuDto child = validMenu("matrix-child", childType, parentId);

        if (accepted) {
            menuService.createMenu(child);
            assertThat(findMenu(child)).isNotNull();
        } else {
            assertThatThrownBy(() -> menuService.createMenu(child))
                    .isInstanceOf(InvalidArgumentException.class);
        }
    }

    @ParameterizedTest(name = "{0} URL length {1}, accepted: {2}")
    @MethodSource("menuUrlBoundaries")
    void menuHttpUrlLengthUsesTheExactFiveHundredCharacterBoundary(
            MenuType type,
            int length,
            boolean accepted) {
        MenuDto menu = validMenu("url-" + type.name().toLowerCase() + '-' + length, type, 0L);
        String url = httpUrl(length);
        if (type == MenuType.EMBEDDED) {
            menu.setIframeSrc(url);
        } else {
            menu.setLink(url);
        }

        if (accepted) {
            menuService.createMenu(menu);
            MenuBo stored = menuService.getMenuByPath(menu.getPath());
            assertThat(type == MenuType.EMBEDDED ? stored.getIframeSrc() : stored.getLink())
                    .hasSize(500);
        } else {
            assertThatThrownBy(() -> menuService.createMenu(menu))
                    .isInstanceOf(InvalidArgumentException.class);
        }
    }

    @Test
    void menuTreeAndRoleMenuBindingsPreserveHierarchyAndOrder() {
        MenuDto root = menu("workspace", "Workspace", "/workspace", MenuType.CATALOG, 0L, 20);
        menuService.createMenu(root);
        MenuBo rootBo = menuService.getMenuByPath("/workspace");
        MenuDto child = menu("dashboard", "Dashboard", "/dashboard", MenuType.MENU, rootBo.getId(), 5);
        child.setComponent("views/dashboard");
        menuService.createMenu(child);
        MenuDto button = menu("dashboard-edit", "Edit", null, MenuType.BUTTON, rootBo.getId(), 1);
        button.setAccessCode("dashboard:edit");
        menuService.createMenu(button);

        assertThat(menuService.getMenuTree()).filteredOn(vo -> "workspace".equals(vo.getName()))
                .singleElement()
                .satisfies(vo -> assertThat(vo.getChildren())
                        .extracting(com.gnilc.auth.authz.rbac.entity.vo.MenuVo::getName)
                        .containsExactly("dashboard-edit", "dashboard"));

        roleService.createRole(role("editor", "Editor"));
        RoleBo editor = roleService.getRoleByCode("editor");
        RoleMenuDto binding = new RoleMenuDto();
        binding.setRoleId(editor.getId());
        Long buttonId = menuService.getMenuByAccessCode("dashboard:edit").getId();
        binding.setMenuIds(List.of(buttonId));
        roleMenuService.saveRoleMenus(binding);

        assertThat(roleMenuService.getMenuIds(editor.getId()))
                .containsExactlyInAnyOrder(rootBo.getId(), buttonId);
    }

    @Test
    void roleMenuBindingsRejectMissingMenusWithoutReplacingTheExistingSet() {
        MenuDto menu = menu("reports", "Reports", "/reports", MenuType.CATALOG, 0L, 10);
        menuService.createMenu(menu);
        Long menuId = menuService.getMenuByPath("/reports").getId();
        roleService.createRole(role("reporter", "Reporter"));
        Long roleId = roleService.getRoleByCode("reporter").getId();
        RoleMenuDto binding = new RoleMenuDto();
        binding.setRoleId(roleId);
        binding.setMenuIds(List.of(menuId));
        roleMenuService.saveRoleMenus(binding);

        binding.setMenuIds(List.of(Long.MAX_VALUE));

        assertThatThrownBy(() -> roleMenuService.saveRoleMenus(binding))
                .isInstanceOf(InvalidArgumentException.class);
        assertThat(roleMenuService.getMenuIds(roleId)).containsExactly(menuId);
    }

    @Test
    void roleMenuBindingsPreserveDisabledMenus() {
        MenuDto disabled = menu("archived-reports", "Archived reports", "/archived-reports",
                MenuType.CATALOG, 0L, 10);
        disabled.setStatus(false);
        menuService.createMenu(disabled);
        Long disabledMenuId = menuService.getMenuByPath("/archived-reports").getId();
        roleService.createRole(role("archivist", "Archivist"));
        Long roleId = roleService.getRoleByCode("archivist").getId();
        RoleMenuDto binding = new RoleMenuDto();
        binding.setRoleId(roleId);
        binding.setMenuIds(List.of(disabledMenuId));

        roleMenuService.saveRoleMenus(binding);

        assertThat(roleMenuService.getMenuIds(roleId)).containsExactly(disabledMenuId);
    }

    @Test
    void roleMenuBindingsRejectDeletedMenusWithoutReplacingTheExistingSet() {
        MenuDto existing = menu("current-reports", "Current reports", "/current-reports",
                MenuType.CATALOG, 0L, 10);
        menuService.createMenu(existing);
        Long existingMenuId = menuService.getMenuByPath("/current-reports").getId();
        MenuDto deleted = menu("deleted-reports", "Deleted reports", "/deleted-reports",
                MenuType.CATALOG, 0L, 20);
        menuService.createMenu(deleted);
        Long deletedMenuId = menuService.getMenuByPath("/deleted-reports").getId();
        roleService.createRole(role("report-owner", "Report owner"));
        Long roleId = roleService.getRoleByCode("report-owner").getId();
        RoleMenuDto binding = new RoleMenuDto();
        binding.setRoleId(roleId);
        binding.setMenuIds(List.of(existingMenuId));
        roleMenuService.saveRoleMenus(binding);
        jdbc.update("update az_menu set del = 1 where id = ?", deletedMenuId);

        binding.setMenuIds(List.of(deletedMenuId));

        assertThatThrownBy(() -> roleMenuService.saveRoleMenus(binding))
                .isInstanceOf(InvalidArgumentException.class);
        assertThat(roleMenuService.getMenuIds(roleId)).containsExactly(existingMenuId);
    }

    @Test
    void menuUpdateRejectsMovingAParentBelowItsDescendant() {
        MenuDto root = menu("settings", "Settings", "/settings", MenuType.CATALOG, 0L, 10);
        menuService.createMenu(root);
        MenuBo rootBo = menuService.getMenuByPath("/settings");
        MenuDto child = menu("users", "Users", "/settings/users", MenuType.MENU, rootBo.getId(), 10);
        child.setComponent("/settings/users/index");
        menuService.createMenu(child);

        MenuDto update = new MenuDto();
        update.setId(rootBo.getId());
        update.setPid(menuService.getMenuByPath("/settings/users").getId());

        assertThatThrownBy(() -> menuService.updateMenu(update))
                .isInstanceOf(InvalidArgumentException.class);
        assertThat(menuService.getById(rootBo.getId()).getPid()).isZero();
    }

    @Test
    void menuUpdatePreservesExactStringsAndClearsNullableRoutingOptions() {
        MenuDto create = menu("Reports", "Reports", "/reports", MenuType.MENU, 0L, 10);
        create.setComponent("/reports/index");
        create.setRedirect("/reports/overview");
        create.setAffixTab(true);
        create.setAffixTabOrder(3);
        create.setMaxNumOfOpenTab(2);
        menuService.createMenu(create);
        MenuBo stored = menuService.getMenuByPath("/reports");

        MenuDto update = menu("Reports", "Reports", "/reports", MenuType.MENU, 0L, 10);
        update.setId(stored.getId());
        update.setName(" Reports ");
        update.setPath(" /reports ");
        update.setComponent(" /reports/index ");
        update.setAffixTab(false);
        menuService.updateMenu(update);

        MenuBo updated = menuService.getById(stored.getId());
        assertThat(updated.getName()).isEqualTo(" Reports ");
        assertThat(updated.getPath()).isEqualTo(" /reports ");
        assertThat(updated.getComponent()).isEqualTo(" /reports/index ");
        assertThat(updated.getRedirect()).isNull();
        assertThat(updated.getAffixTabOrder()).isNull();
        assertThat(updated.getMaxNumOfOpenTab()).isNull();
    }

    @Test
    void menuRemovalDeletesTheWholeSubtreeAndItsRoleBindings() {
        MenuDto root = menu("operations", "Operations", "/operations", MenuType.CATALOG, 0L, 10);
        menuService.createMenu(root);
        MenuBo rootBo = menuService.getMenuByPath("/operations");
        MenuDto child = menu("jobs", "Jobs", "/operations/jobs", MenuType.MENU, rootBo.getId(), 10);
        child.setComponent("/operations/jobs/index");
        menuService.createMenu(child);
        MenuBo childBo = menuService.getMenuByPath("/operations/jobs");
        MenuDto button = menu("jobs-run", "Run jobs", null, MenuType.BUTTON, childBo.getId(), 10);
        button.setAccessCode("jobs:run");
        menuService.createMenu(button);
        Long buttonId = menuService.getMenuByAccessCode("jobs:run").getId();
        roleService.createRole(role("operator", "Operator"));
        Long roleId = roleService.getRoleByCode("operator").getId();
        RoleMenuDto binding = new RoleMenuDto();
        binding.setRoleId(roleId);
        binding.setMenuIds(List.of(buttonId));
        roleMenuService.saveRoleMenus(binding);
        jdbc.update("update az_menu set del = 1 where id = ?", childBo.getId());

        menuService.removeMenu(rootBo.getId());

        assertThat(menuService.getById(rootBo.getId())).isNull();
        assertThat(menuService.getById(childBo.getId())).isNull();
        assertThat(menuService.getById(buttonId)).isNull();
        assertThat(roleMenuService.getMenuIds(roleId)).isEmpty();
        assertThat(jdbc.queryForObject("""
                select count(*) from az_menu
                where id in (?, ?, ?) and del = 1
                """, Integer.class, rootBo.getId(), childBo.getId(), buttonId)).isEqualTo(3);
    }

    @Test
    void menuRoutesKeepReachableEnabledNavigationAndMapVbenComponents() {
        MenuDto tools = menu("Tools", "Tools", "/tools", MenuType.CATALOG, 0L, 10);
        menuService.createMenu(tools);
        Long toolsId = menuService.getMenuByPath("/tools").getId();
        MenuDto audit = menu("Audit", "Audit", "audit", MenuType.MENU, toolsId, 1);
        audit.setComponent("/tools/audit/index");
        audit.setQuery("{\"tab\":\"recent\"}");
        menuService.createMenu(audit);
        Long auditId = menuService.getMenuByPath("audit").getId();
        MenuDto button = menu("AuditExport", "Export", null, MenuType.BUTTON, auditId, 1);
        button.setAccessCode("audit:export");
        menuService.createMenu(button);
        Long buttonId = menuService.getMenuByAccessCode("audit:export").getId();

        MenuDto embedded = menu("Documentation", "Documentation", "/docs", MenuType.EMBEDDED, 0L, 20);
        embedded.setIframeSrc("https://example.test/docs");
        menuService.createMenu(embedded);
        Long embeddedId = menuService.getMenuByPath("/docs").getId();
        MenuDto link = menu("Repository", "Repository", "/repository", MenuType.LINK, 0L, 30);
        link.setLink("https://example.test/repository");
        menuService.createMenu(link);
        Long linkId = menuService.getMenuByPath("/repository").getId();
        MenuDto empty = menu("Empty", "Empty", "/empty", MenuType.CATALOG, 0L, 40);
        menuService.createMenu(empty);
        Long emptyId = menuService.getMenuByPath("/empty").getId();

        MenuDto disabled = menu("Disabled", "Disabled", "/disabled", MenuType.CATALOG, 0L, 50);
        disabled.setStatus(false);
        menuService.createMenu(disabled);
        Long disabledId = menuService.getMenuByPath("/disabled").getId();
        MenuDto hiddenChild = menu("HiddenChild", "Hidden child", "child", MenuType.MENU, disabledId, 1);
        hiddenChild.setComponent("/disabled/child/index");
        menuService.createMenu(hiddenChild);
        Long hiddenChildId = menuService.getMenuByPath("child").getId();

        List<MenuRouteVo> routes = menuService.getMenuRoutes(List.of(
                auditId, buttonId, embeddedId, linkId, emptyId, hiddenChildId, Long.MAX_VALUE));

        assertThat(routes).extracting(MenuRouteVo::getName)
                .containsExactly("Tools", "Documentation", "Repository");
        MenuRouteVo toolsRoute = routes.get(0);
        assertThat(toolsRoute.getComponent()).isNull();
        assertThat(toolsRoute.getChildren()).singleElement().satisfies(route -> {
            assertThat(route.getName()).isEqualTo("Audit");
            assertThat(route.getComponent()).isEqualTo("/tools/audit/index");
            assertThat(route.getMeta().getQuery()).containsEntry("tab", "recent");
            assertThat(route.getChildren()).isEmpty();
        });
        assertThat(routes.get(1).getComponent()).isEqualTo("IFrameView");
        assertThat(routes.get(2).getComponent()).isEqualTo("IFrameView");
    }

    @Test
    void linkMenusRequireAndPersistTheFrontendGeneratedPath() {
        MenuDto link = menu("Support", "Support", null, MenuType.LINK, 0L, 10);
        link.setLink("https://example.test/support");

        assertThatThrownBy(() -> menuService.createMenu(link))
                .isInstanceOf(InvalidArgumentException.class);

        link.setPath("/support");
        menuService.createMenu(link);

        assertThat(menuService.getMenuByPath("/support"))
                .extracting(MenuBo::getLink)
                .isEqualTo("https://example.test/support");
    }

    @Test
    void publicPermissionLoaderReturnsOnlyPublicEntries() {
        permissionService.createPermission(permission("public:health", "Health", "/health", true));
        permissionService.createPermission(permission("private:health", "Private health", "/private-health", false));

        assertThat(cacheLoader.loadPublicAccessPermissions())
                .contains(new Permission("public:health"))
                .doesNotContain(new Permission("private:health"));
    }

    private RoleDto role(String code, String name) {
        RoleDto dto = new RoleDto();
        dto.setCode(code);
        dto.setName(name);
        return dto;
    }

    private PermissionDto permission(String code, String name, String target, boolean publicAccess) {
        PermissionDto dto = new PermissionDto();
        dto.setCode(code);
        dto.setName(name);
        dto.setTargetIdentifier(target);
        dto.setPublicAccess(publicAccess);
        return dto;
    }

    private MenuDto menu(String name, String title, String path, MenuType type, long pid, int order) {
        MenuDto dto = new MenuDto();
        dto.setName(name);
        dto.setTitle(title);
        dto.setPath(path);
        dto.setType(type);
        dto.setPid(pid);
        dto.setOrder(order);
        dto.setStatus(true);
        return dto;
    }

    private long createMatrixParent(MenuType parentType) {
        if (parentType == null) {
            return 0L;
        }
        long parentPid = 0L;
        if (parentType == MenuType.BUTTON) {
            MenuDto container = validMenu("matrix-container", MenuType.CATALOG, 0L);
            menuService.createMenu(container);
            parentPid = menuService.getMenuByPath(container.getPath()).getId();
        }
        MenuDto parent = validMenu("matrix-parent", parentType, parentPid);
        menuService.createMenu(parent);
        return findMenu(parent).getId();
    }

    private MenuDto validMenu(String name, MenuType type, long pid) {
        MenuDto dto = menu(
                name,
                name,
                type == MenuType.BUTTON ? null : '/' + name,
                type,
                pid,
                10);
        switch (type) {
            case MENU -> dto.setComponent("/views/" + name);
            case BUTTON -> dto.setAccessCode(name + ":action");
            case EMBEDDED -> dto.setIframeSrc("https://example.test/" + name);
            case LINK -> dto.setLink("https://example.test/" + name);
            case CATALOG -> {
            }
        }
        return dto;
    }

    private MenuBo findMenu(MenuDto dto) {
        return dto.getType() == MenuType.BUTTON
                ? menuService.getMenuByAccessCode(dto.getAccessCode())
                : menuService.getMenuByPath(dto.getPath());
    }

    private static Stream<Arguments> menuParentChildCases() {
        Stream.Builder<Arguments> cases = Stream.builder();
        for (MenuType childType : MenuType.values()) {
            cases.add(Arguments.of("root", null, childType, childType != MenuType.BUTTON));
        }
        for (MenuType parentType : MenuType.values()) {
            for (MenuType childType : MenuType.values()) {
                boolean accepted = parentType == MenuType.CATALOG
                        || (parentType == MenuType.MENU && childType == MenuType.BUTTON);
                cases.add(Arguments.of(parentType.name().toLowerCase(), parentType, childType, accepted));
            }
        }
        return cases.build();
    }

    private static Stream<Arguments> menuUrlBoundaries() {
        return Stream.of(
                Arguments.of(MenuType.EMBEDDED, 500, true),
                Arguments.of(MenuType.EMBEDDED, 501, false),
                Arguments.of(MenuType.LINK, 500, true),
                Arguments.of(MenuType.LINK, 501, false));
    }

    private static String httpUrl(int length) {
        String prefix = "https://example.test/";
        return prefix + "a".repeat(length - prefix.length());
    }

    private int activeRelationCount(String table, String ownerColumn, Long ownerId) {
        return jdbc.queryForObject(
                "select count(*) from " + table + " where " + ownerColumn + " = ? and del = 0",
                Integer.class,
                ownerId);
    }
}
