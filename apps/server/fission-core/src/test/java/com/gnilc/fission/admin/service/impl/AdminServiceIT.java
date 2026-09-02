package com.gnilc.fission.admin.service.impl;

import com.gnilc.auth.authz.rbac.entity.bo.RoleBo;
import com.gnilc.auth.authz.rbac.entity.dto.RoleDto;
import com.gnilc.auth.authn.context.DefaultAccessPrincipal;
import com.gnilc.common.exception.AuthenticationFailedException;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnauthorizedException;
import com.gnilc.auth.authz.rbac.service.RoleService;
import com.gnilc.fission.admin.cache.AdminCacheService;
import com.gnilc.fission.admin.entity.bo.AdminBo;
import com.gnilc.fission.admin.entity.dto.AdminDto;
import com.gnilc.fission.admin.entity.dto.AdminPageDto;
import com.gnilc.fission.admin.entity.dto.AdminRoleDto;
import com.gnilc.fission.admin.entity.vo.AdminTokenVo;
import com.gnilc.fission.admin.service.AdminService;
import com.gnilc.fission.admin.entity.vo.AdminVo;
import com.gnilc.fission.session.AdminSessionManager;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.test.cleanup.RedisCleaner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class AdminServiceIT {
    @Autowired private AdminService adminService;
    @Autowired private AdminCacheService adminCache;
    @Autowired private RoleService roleService;
    @Autowired private RedisConnectionFactory redis;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AdminSessionManager adminSessionManager;

    @BeforeEach
    void cleanRedisBeforeTest() {
        cleanRedis();
        ensureRole("admin");
    }

    @AfterEach
    void cleanRedisAfterTest() {
        RequestContextHolder.resetRequestAttributes();
        cleanRedis();
    }

    private void cleanRedis() {
        new RedisCleaner(redis).flushDatabase();
    }

    @Test
    void createLoginPageAndRemoveAdminRemainConsistentWithRbacUser() {
        ensureRole("operator");
        AdminDto create = admin("alice", "Strong#123", List.of("operator"));
        adminService.createAdmin(create);
        AdminBo stored = adminService.getAdminByUsername("alice");

        assertThat(stored.getUserId()).isNotNull();
        assertThat(new BCryptPasswordEncoder().matches("Strong#123", stored.getPassword())).isTrue();
        assertThat(adminService.getRoleCodes(stored.getUserId()))
                .containsExactlyInAnyOrder("admin", "operator");

        AdminTokenVo token = adminService.login("alice", "Strong#123");
        assertThat(token).isNotNull();
        assertThat(token.getAccessToken()).startsWith("sys_admin." + stored.getUserId() + ".");
        adminService.createAdmin(admin("other-admin", "Strong#123", null));
        AdminTokenVo otherToken = adminService.login("other-admin", "Strong#123");

        AdminPageDto query = new AdminPageDto();
        query.setUsername("alice");
        assertThat(adminService.getAdminPage(query).getList())
                .extracting(com.gnilc.fission.admin.entity.vo.AdminVo::getUsername)
                .containsExactly("alice");

        authenticateAs(adminService.getAdminByUsername("other-admin").getUserId());
        adminService.removeAdmin(stored.getId());
        assertThat(adminService.getAdmin(stored.getId())).isNull();
        assertThatThrownBy(() -> adminService.login("alice", "Strong#123"))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect username or password.");
        assertThat(adminSessionManager.validateAccessToken(token.getAccessToken())).isNull();
        assertThatThrownBy(() -> adminService.refresh(token.getRefreshToken()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your login has expired. Please sign in again.");
        assertThat(adminSessionManager.validateAccessToken(otherToken.getAccessToken()))
                .isEqualTo(adminService.getAdminByUsername("other-admin").getUserId());
        assertThat(adminService.refresh(otherToken.getRefreshToken())).isNotNull();
        assertThat(jdbc.queryForObject(
                "select username from sys_admin where id = ?", String.class, stored.getId()))
                .isEqualTo("alice_del_" + stored.getId());
        assertThat(jdbc.queryForObject(
                "select del from az_user where id = ?", Integer.class, stored.getUserId()))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                select count(*)
                  from az_user_role
                 where user_id = ? and del = 0
                """, Integer.class, stored.getUserId())).isZero();

        adminService.createAdmin(admin("alice", "Replacement#123", List.of("operator")));
        assertThat(adminService.getAdminByUsername("alice").getId()).isNotEqualTo(stored.getId());
    }

    @Test
    void updateCanReplaceRolesChangePasswordAndDisableSessions() {
        ensureRole("reviewer");
        adminService.createAdmin(admin("bob", "Initial#123", List.of()));
        AdminBo bob = adminService.getAdminByUsername("bob");
        AdminTokenVo firstBobSession = adminService.login("bob", "Initial#123");
        AdminTokenVo secondBobSession = adminService.login("bob", "Initial#123");
        adminService.createAdmin(admin("still-enabled", "Initial#123", List.of()));
        AdminTokenVo enabledSession = adminService.login("still-enabled", "Initial#123");

        AdminDto update = new AdminDto();
        update.setId(bob.getId());
        update.setPassword("Changed#456");
        update.setNickname("Robert");
        update.setStatus(false);
        update.setRoleCodes(List.of("reviewer"));
        authenticateAs(adminService.getAdminByUsername("still-enabled").getUserId());
        adminService.updateAdmin(update);

        assertThat(adminService.getAdmin(bob.getId()).getNickname()).isEqualTo("Robert");
        assertThat(adminService.getRoleCodes(bob.getUserId()))
                .containsExactlyInAnyOrder("admin", "reviewer");
        assertThatThrownBy(() -> adminService.login("bob", "Changed#456"))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect username or password.");
        assertThat(adminSessionManager.validateAccessToken(firstBobSession.getAccessToken())).isNull();
        assertThat(adminSessionManager.validateAccessToken(secondBobSession.getAccessToken())).isNull();
        assertThatThrownBy(() -> adminService.refresh(firstBobSession.getRefreshToken()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your login has expired. Please sign in again.");
        assertThatThrownBy(() -> adminService.refresh(secondBobSession.getRefreshToken()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your login has expired. Please sign in again.");
        assertThat(adminSessionManager.validateAccessToken(enabledSession.getAccessToken()))
                .isEqualTo(adminService.getAdminByUsername("still-enabled").getUserId());
        assertThat(adminService.refresh(enabledSession.getRefreshToken())).isNotNull();
    }

    @Test
    void updateRejectsBlankPasswordAndKeepsPasswordWhenNull() {
        adminService.createAdmin(admin("password-kept", "Initial#123", List.of()));
        AdminBo stored = adminService.getAdminByUsername("password-kept");

        AdminDto blankPassword = new AdminDto();
        blankPassword.setId(stored.getId());
        blankPassword.setPassword("  ");
        assertThatThrownBy(() -> adminService.updateAdmin(blankPassword))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessageContaining("Password must be 8 to 32 characters");
        assertThat(adminService.login("password-kept", "Initial#123")).isNotNull();

        AdminDto nullPassword = new AdminDto();
        nullPassword.setId(stored.getId());
        nullPassword.setPassword(null);
        adminService.updateAdmin(nullPassword);
        assertThat(adminService.login("password-kept", "Initial#123")).isNotNull();
    }

    @Test
    void updateClearsExplicitlySubmittedNullableProfileFields() {
        AdminDto create = admin("profile-clear", "Initial#123", List.of());
        create.setAvatar("images/2026/08/05/79f91166-e852-4a9d-a419-dabfb427cb8c.png");
        create.setDesc("Temporary description");
        adminService.createAdmin(create);
        AdminBo stored = adminService.getAdminByUsername("profile-clear");

        AdminDto omitted = new AdminDto();
        omitted.setId(stored.getId());
        omitted.setNickname("Profile unchanged");
        adminService.updateAdmin(omitted);
        assertThat(adminService.getAdmin(stored.getId())).satisfies(admin -> {
            assertThat(admin.getAvatar()).isEqualTo(
                    "images/2026/08/05/79f91166-e852-4a9d-a419-dabfb427cb8c.png");
            assertThat(admin.getDescription()).isEqualTo("Temporary description");
        });

        AdminDto update = new AdminDto();
        update.setId(stored.getId());
        update.setAvatar(null);
        update.setDesc(null);
        adminService.updateAdmin(update);

        AdminBo updated = adminService.getAdmin(stored.getId());
        assertThat(updated.getAvatar()).isNull();
        assertThat(updated.getDescription()).isNull();
    }

    @Test
    void roleReplacementSupportsEmptyListAndRejectsUnknownRole() {
        ensureRole("operator");
        adminService.createAdmin(admin("carol", "Strong#123", List.of("operator")));
        AdminBo carol = adminService.getAdminByUsername("carol");

        AdminDto profileOnly = new AdminDto();
        profileOnly.setId(carol.getId());
        profileOnly.setNickname("Carol Updated");
        adminService.updateAdmin(profileOnly);
        assertThat(adminService.getRoleCodes(carol.getUserId()))
                .containsExactlyInAnyOrder("admin", "operator");

        AdminRoleDto clear = new AdminRoleDto();
        clear.setId(carol.getId());
        clear.setRoleCodes(List.of());
        adminService.saveAdminRoles(clear);
        // The class-level test transaction reaches BEFORE_COMMIT only after this assertion.
        adminCache.removeRoleCodes(carol.getUserId());
        assertThat(adminService.getRoleCodes(carol.getUserId())).containsExactly("admin");

        clear.setRoleCodes(List.of("operator"));
        adminService.saveAdminRoles(clear);
        adminCache.removeRoleCodes(carol.getUserId());
        assertThat(adminService.getRoleCodes(carol.getUserId()))
                .containsExactlyInAnyOrder("admin", "operator");

        AdminDto clearThroughUpdate = new AdminDto();
        clearThroughUpdate.setId(carol.getId());
        clearThroughUpdate.setRoleCodes(List.of());
        adminService.updateAdmin(clearThroughUpdate);
        adminCache.removeRoleCodes(carol.getUserId());
        assertThat(adminService.getRoleCodes(carol.getUserId())).containsExactly("admin");

        clear.setRoleCodes(List.of("missing"));
        assertThatThrownBy(() -> adminService.saveAdminRoles(clear))
                .isInstanceOf(IllegalConditionException.class);
    }

    @Test
    void createRejectsDuplicateUsernames() {
        adminService.createAdmin(admin("unique", "Strong#123", null));
        assertThatThrownBy(() -> adminService.createAdmin(admin("unique", "Another#123", null)))
                .isInstanceOf(InvalidArgumentException.class);
    }

    @ParameterizedTest(name = "accepts {0}")
    @MethodSource("validPasswordBoundaries")
    void createAcceptsPasswordLengthBoundaries(String username, String password) {
        adminService.createAdmin(admin(username, password, null));

        assertThat(adminService.login(username, password)).isNotNull();
    }

    @ParameterizedTest(name = "rejects {0}")
    @MethodSource("invalidPasswordBoundaries")
    void createRejectsEveryPasswordComplexityBoundary(String caseName, String password) {
        assertThatThrownBy(() -> adminService.createAdmin(admin("invalid-" + caseName, password, null)))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessageContaining("Password must be 8 to 32 characters");
    }

    @Test
    void createDefaultsMissingHomePathAndRejectsBlankHomePath() {
        AdminDto missing = admin("home-missing", "Strong#123", List.of());
        missing.setHomePath(null);
        adminService.createAdmin(missing);
        assertThat(adminService.getAdminByUsername("home-missing").getHomePath())
                .isEqualTo("/dashboard");

        AdminDto blank = admin("home-blank", "Strong#123", List.of());
        blank.setHomePath("  ");
        assertThatThrownBy(() -> adminService.createAdmin(blank))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Home path format is invalid.");
    }

    @Test
    void pageFiltersOrdersProfilesAndDeduplicatesRoleCodes() {
        ensureRole("operator");
        AdminDto first = admin("page-one", "Strong#123", List.of("operator"));
        first.setNickname("Team Alpha");
        first.setAvatar("images/2026/08/05/458c36d8-f4c3-4270-87f2-55518b553efd.png");
        first.setDesc("First operator");
        adminService.createAdmin(first);
        AdminBo firstStored = adminService.getAdminByUsername("page-one");

        AdminDto second = admin("page-two", "Strong#123", List.of("operator"));
        second.setNickname("Team Beta");
        adminService.createAdmin(second);
        AdminDto disabled = admin("page-disabled", "Strong#123", List.of("operator"));
        disabled.setNickname("Team Disabled");
        disabled.setStatus(false);
        adminService.createAdmin(disabled);

        Long operatorRoleId = roleService.getRoleByCode("operator").getId();
        jdbc.update("""
                insert into az_user_role (del, create_time, user_id, role_id)
                values (0, now(), ?, ?)
                """, firstStored.getUserId(), operatorRoleId);

        AdminPageDto query = new AdminPageDto();
        query.setNickname("Team");
        query.setStatus(true);
        List<AdminVo> page = adminService.getAdminPage(query).getList();

        assertThat(page).extracting(AdminVo::getUsername)
                .containsExactly("page-two", "page-one");
        assertThat(page.get(1).getAvatar()).isEqualTo(
                "images/2026/08/05/458c36d8-f4c3-4270-87f2-55518b553efd.png");
        assertThat(page.get(1).getAvatarUrl()).isNull();
        assertThat(page.get(1).getDesc()).isEqualTo("First operator");
        assertThat(page.get(1).getHomePath()).isEqualTo("/workspace");
        assertThat(page.get(1).getStatus()).isTrue();
        assertThat(page.get(1).getRoleCodes())
                .containsExactlyInAnyOrder("admin", "operator");
    }

    private AdminDto admin(String username, String password, List<String> roleCodes) {
        AdminDto dto = new AdminDto();
        dto.setUsername(username);
        dto.setPassword(password);
        dto.setNickname(username);
        dto.setHomePath("/workspace");
        dto.setStatus(true);
        dto.setRoleCodes(roleCodes);
        return dto;
    }

    private static Stream<Arguments> validPasswordBoundaries() {
        return Stream.of(
                Arguments.of("password-length-8", "Aa1#aaaa"),
                Arguments.of("password-length-32", "Aa1#" + "a".repeat(28)));
    }

    private static Stream<Arguments> invalidPasswordBoundaries() {
        return Stream.of(
                Arguments.of("length-7", "Aa1#aaa"),
                Arguments.of("length-33", "Aa1#" + "a".repeat(29)),
                Arguments.of("uppercase", "aa1#aaaa"),
                Arguments.of("lowercase", "AA1#AAAA"),
                Arguments.of("digit", "Aa#aaaaa"),
                Arguments.of("special", "Aa1aaaaa"),
                Arguments.of("space", "Aa1# aaa"),
                Arguments.of("tab", "Aa1#\taaa"),
                Arguments.of("newline", "Aa1#\naaa"));
    }

    private void ensureRole(String code) {
        if (roleService.getRoleByCode(code) != null) {
            return;
        }
        RoleDto dto = new RoleDto();
        dto.setCode(code);
        dto.setName(code);
        roleService.createRole(dto);
    }

    private void authenticateAs(Long userId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setUserPrincipal(DefaultAccessPrincipal.of(userId));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
