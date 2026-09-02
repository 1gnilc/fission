package com.gnilc.fission.admin.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.gnilc.auth.authn.context.DefaultAccessPrincipal;
import com.gnilc.auth.authz.rbac.entity.vo.MenuRouteVo;
import com.gnilc.auth.authz.rbac.service.MenuService;
import com.gnilc.auth.authz.rbac.service.RoleMenuService;
import com.gnilc.auth.authz.rbac.service.RoleService;
import com.gnilc.auth.authz.rbac.service.UserRoleService;
import com.gnilc.auth.authz.rbac.service.UserService;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.AuthenticationFailedException;
import com.gnilc.common.exception.UnauthorizedException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.admin.cache.AdminCacheService;
import com.gnilc.fission.admin.dao.AdminDao;
import com.gnilc.fission.admin.entity.bo.AdminBo;
import com.gnilc.fission.admin.entity.dto.AdminDto;
import com.gnilc.fission.admin.entity.vo.AdminVo;
import com.gnilc.fission.admin.event.AdminEvent;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.session.AdminSessionManager;
import com.gnilc.fission.session.SessionTokenPair;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    private static final long ADMIN_ID = 41L;
    private static final long USER_ID = 84L;
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    @Mock
    private AdminDao adminDao;
    @Mock
    private AdminSessionManager adminSessionManager;
    @Mock
    private AdminCacheService cacheService;
    @Mock
    private RoleService roleService;
    @Mock
    private MenuService menuService;
    @Mock
    private RoleMenuService roleMenuService;
    @Mock
    private UserService userService;
    @Mock
    private UserRoleService userRoleService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AdminServiceImpl adminService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        if (TableInfoHelper.getTableInfo(AdminBo.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), "admin-service-test"),
                    AdminBo.class);
        }
        LocaleContextHolder.setLocale(Locale.US);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasenames("i18n/rbac/messages", "i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        I18nMessageService i18nMessageService = new I18nMessageService(source, "en-US");
        adminService = spy(new AdminServiceImpl(
                adminSessionManager,
                cacheService,
                roleService,
                menuService,
                roleMenuService,
                userService,
                userRoleService,
                eventPublisher,
                new UserContextService(i18nMessageService),
                i18nMessageService));
        lenient().when(cacheService.getUserInfo(any(), any()))
                .thenAnswer(invocation -> ((Supplier<AdminVo>) invocation.getArgument(1)).get());
        lenient().when(cacheService.getRoleCodes(any(), any()))
                .thenAnswer(invocation -> ((Supplier<List<String>>) invocation.getArgument(1)).get());
        lenient().when(cacheService.getMenuAccessCodes(any(), any()))
                .thenAnswer(invocation -> ((Supplier<List<String>>) invocation.getArgument(1)).get());
        lenient().when(cacheService.getMenuRoutes(any(), any()))
                .thenAnswer(invocation -> ((Supplier<List<MenuRouteVo>>) invocation.getArgument(1)).get());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setUserPrincipal(DefaultAccessPrincipal.of(USER_ID));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void loginCreatesAnAdminSessionForValidCredentials() {
        AdminBo admin = currentAdmin();
        doReturn(admin).when(adminService).getAdminByUsername("admin");
        when(adminSessionManager.createSession(USER_ID)).thenReturn(SessionTokenPair.of("access", "refresh"));

        var token = adminService.login("admin", "Initial#123");

        assertThat(token.getAccessToken()).isEqualTo("access");
        assertThat(token.getRefreshToken()).isEqualTo("refresh");
        verify(adminSessionManager).createSession(USER_ID);
    }

    @Test
    void loginRejectsInvalidCredentialsAndDisabledAdmins() {
        assertThatThrownBy(() -> adminService.login(null, "Initial#123"))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect username or password.");
        assertThatThrownBy(() -> adminService.login("admin", " "))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect username or password.");

        AdminBo admin = currentAdmin();
        admin.setStatus(false);
        doReturn(admin).when(adminService).getAdminByUsername("admin");
        assertThatThrownBy(() -> adminService.login("admin", "Initial#123"))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect username or password.");

        admin.setStatus(true);
        assertThatThrownBy(() -> adminService.login("admin", "wrong"))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect username or password.");
        verify(adminSessionManager, never()).createSession(any());
    }

    @Test
    void getUserInfoKeepsTheCachedAvatarObjectKeyForResponseProcessing() {
        String objectKey = "images/2026/08/05/admin.png";
        AdminVo cached = new AdminVo();
        cached.setAvatar(objectKey);
        doReturn(cached).when(cacheService).getUserInfo(any(), any());
        doReturn(List.of("admin")).when(adminService).getRoleCodes(USER_ID);

        AdminVo result = adminService.getUserInfo();

        assertThat(result.getAvatar()).isEqualTo(objectKey);
        assertThat(result.getAvatarUrl()).isNull();
        assertThat(result.getRoleCodes()).containsExactly("admin");
    }

    @Test
    void refreshAndLogoutDelegateToTheAdminSessionManager() {
        when(adminSessionManager.refreshSession("refresh"))
                .thenReturn(SessionTokenPair.of("new-access", "refresh"));
        when(adminSessionManager.logout("refresh")).thenReturn(true);

        var token = adminService.refresh("refresh");

        assertThat(token.getAccessToken()).isEqualTo("new-access");
        assertThat(token.getRefreshToken()).isEqualTo("refresh");
        adminService.logout("refresh");
        verify(adminSessionManager).logout("refresh");
    }

    @Test
    void refreshRejectsMissingAndInvalidRefreshTokens() {
        when(adminSessionManager.refreshSession("invalid")).thenReturn(null);

        assertThatThrownBy(() -> adminService.refresh(" "))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your login has expired. Please sign in again.");
        assertThatThrownBy(() -> adminService.refresh("invalid"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your login has expired. Please sign in again.");
    }

    @Test
    void logoutRejectsMissingAndInvalidRefreshTokens() {
        when(adminSessionManager.logout("invalid")).thenReturn(false);

        assertThatThrownBy(() -> adminService.logout(null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Unauthorized.");
        assertThatThrownBy(() -> adminService.logout("invalid"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Unauthorized.");
    }

    @Test
    void updateProfileUsesCurrentUserAndOnlyWritesEditableFields() {
        stubQueryChain();
        stubUpdateChain();
        when(adminDao.selectOne(any())).thenReturn(currentAdmin());
        when(adminDao.update(isNull(), any())).thenReturn(1);
        AdminDto profile = new AdminDto();
        profile.setId(999L);
        profile.setUsername("other");
        profile.setNickname("Updated Admin");
        profile.setAvatar("images/admin.webp");
        profile.setDesc("Operations lead");
        profile.setHomePath("/other");
        profile.setStatus(false);

        adminService.updateProfile(profile);

        ArgumentCaptor<Wrapper<AdminBo>> update = wrapperCaptor();
        verify(adminDao).update(isNull(), update.capture());
        Wrapper<AdminBo> wrapper = update.getValue();
        LambdaUpdateWrapper<AdminBo> lambdaUpdate = asLambdaUpdate(wrapper);
        assertThat(wrapper.getSqlSet())
                .contains("nickname", "avatar", "description")
                .doesNotContain("username", "home_path", "status");
        assertThat(wrapper.getSqlSegment()).contains("id");
        assertThat(lambdaUpdate.getParamNameValuePairs())
                .containsValue("Updated Admin")
                .containsValue("images/admin.webp")
                .containsValue("Operations lead")
                .containsValue(ADMIN_ID);
        verify(eventPublisher).publishEvent(new AdminEvent(AdminEvent.Action.UPDATE, USER_ID));
    }

    @Test
    void updateProfileRejectsOversizedProfileFieldsBeforeWriting() {
        AdminDto profile = new AdminDto();
        profile.setNickname("n".repeat(256));

        assertThatThrownBy(() -> adminService.updateProfile(profile))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Nickname must be at most 255 characters.");

        profile.setNickname("Admin");
        profile.setAvatar("a".repeat(501));
        assertThatThrownBy(() -> adminService.updateProfile(profile))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Avatar object key must be at most 500 characters.");

        profile.setAvatar(null);
        profile.setDesc("d".repeat(501));
        assertThatThrownBy(() -> adminService.updateProfile(profile))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Description must be at most 500 characters.");
        verify(adminDao, never()).update(isNull(), any());
    }

    @Test
    void updateProfileRejectsNicknameOutsideItsTextFormat() {
        AdminDto profile = new AdminDto();
        profile.setNickname(" Updated Admin ");

        assertThatThrownBy(() -> adminService.updateProfile(profile))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Nickname format is invalid.");

        verify(adminDao, never()).update(isNull(), any());
    }

    @Test
    void updateProfileAcceptsAvatarValuesWithoutObjectKeyValidation() {
        stubQueryChain();
        stubUpdateChain();
        when(adminDao.selectOne(any())).thenReturn(currentAdmin());
        when(adminDao.update(isNull(), any())).thenReturn(1);
        AdminDto profile = new AdminDto();
        profile.setNickname("Admin");
        profile.setAvatar("https://images.example.test/avatar.png");

        adminService.updateProfile(profile);

        ArgumentCaptor<Wrapper<AdminBo>> update = wrapperCaptor();
        verify(adminDao).update(isNull(), update.capture());
        assertThat(asLambdaUpdate(update.getValue()).getParamNameValuePairs())
                .containsValue("https://images.example.test/avatar.png");
    }

    @Test
    void updateProfileUsesTheRequestLocaleForValidationErrors() {
        LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
        AdminDto profile = new AdminDto();
        profile.setNickname("n".repeat(256));

        assertThatThrownBy(() -> adminService.updateProfile(profile))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("昵称长度不能超过 255 个字符。");
    }

    @Test
    void updatePasswordEncodesPasswordAndRevokesAllCurrentUserSessions() {
        stubQueryChain();
        stubUpdateChain();
        when(adminDao.selectOne(any())).thenReturn(currentAdmin());
        when(adminDao.update(isNull(), any())).thenReturn(1);

        adminService.updatePassword("Initial#123", "Changed#456");

        ArgumentCaptor<Wrapper<AdminBo>> update = wrapperCaptor();
        verify(adminDao).update(isNull(), update.capture());
        assertThat(asLambdaUpdate(update.getValue()).getParamNameValuePairs().values())
                .anyMatch(value -> value instanceof String passwordHash
                        && PASSWORD_ENCODER.matches("Changed#456", passwordHash));
        verify(adminSessionManager).cleanupUserSessions(USER_ID);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void updatePasswordRejectsWrongCurrentPasswordWithoutWritingOrRevokingSessions() {
        stubQueryChain();
        when(adminDao.selectOne(any())).thenReturn(currentAdmin());

        assertThatThrownBy(() -> adminService.updatePassword("Wrong#123", "Changed#456"))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Current password is incorrect.");
        verify(adminDao, never()).update(isNull(), any());
        verify(adminSessionManager, never()).cleanupUserSessions(any());
    }

    @Test
    void getMenuRoutesUsesTheCurrentUserRoleMenuBindings() {
        MenuRouteVo route = new MenuRouteVo();
        route.setName("Dashboard");
        when(userRoleService.getRoleIds(USER_ID)).thenReturn(List.of(21L));
        when(roleMenuService.getMenuIds(List.of(21L))).thenReturn(List.of(31L));
        when(menuService.getMenuRoutes(List.of(31L))).thenReturn(List.of(route));

        assertThat(adminService.getMenuRoutes()).containsExactly(route);
        verify(cacheService).getMenuRoutes(any(), any());
        verify(userRoleService).getRoleIds(USER_ID);
        verify(roleMenuService).getMenuIds(List.of(21L));
        verify(menuService).getMenuRoutes(List.of(31L));
    }

    @Test
    void updateAdminRejectsDisablingTheCurrentAdministrator() {
        AdminBo current = currentAdmin();
        doReturn(current).when(adminService).getAdmin(ADMIN_ID);
        AdminDto update = new AdminDto();
        update.setId(ADMIN_ID);
        update.setUsername("admin");
        update.setNickname("Administrator");
        update.setStatus(false);

        assertThatThrownBy(() -> adminService.updateAdmin(update))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The current administrator cannot disable itself.");
        verify(adminService, never()).updateById(any());
    }

    @ParameterizedTest(name = "status {0} -> {1}, revoke sessions: {2}")
    @MethodSource("statusTransitions")
    void updateAdminRevokesSessionsOnlyWhenAnEnabledAdministratorIsDisabled(
            Boolean currentStatus,
            Boolean submittedStatus,
            boolean shouldRevokeSessions) {
        AdminBo target = currentAdmin();
        target.setUserId(USER_ID + 1);
        target.setStatus(currentStatus);
        doReturn(target).when(adminService).getAdmin(ADMIN_ID);
        doReturn(true).when(adminService).updateById(any());
        AdminDto update = new AdminDto();
        update.setId(ADMIN_ID);
        update.setStatus(submittedStatus);

        adminService.updateAdmin(update);

        if (shouldRevokeSessions) {
            verify(adminSessionManager).cleanupUserSessions(USER_ID + 1);
        } else {
            verify(adminSessionManager, never()).cleanupUserSessions(any());
        }
        verify(eventPublisher).publishEvent(new AdminEvent(AdminEvent.Action.UPDATE, USER_ID + 1));
    }

    @Test
    void createAdminRejectsWhitespaceOnlyNicknames() {
        AdminDto create = new AdminDto();
        create.setUsername("operator");
        create.setPassword("Strong#123");
        create.setNickname("   ");

        assertThatThrownBy(() -> adminService.createAdmin(create))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Nickname format is invalid.");
        verify(userService, never()).createUser();
    }

    @Test
    void removeAdminRejectsDeletingTheCurrentAdministrator() {
        AdminBo current = currentAdmin();
        doReturn(current).when(adminService).getById(ADMIN_ID);

        assertThatThrownBy(() -> adminService.removeAdmin(ADMIN_ID))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The current administrator cannot delete itself.");
        verify(adminSessionManager, never()).cleanupUserSessions(any());
        verify(adminService, never()).removeById(ADMIN_ID);
    }

    @Test
    void removeAdminPreservesUnicodeBoundariesInTheReleasedUsername() {
        AdminBo target = currentAdmin();
        target.setUserId(USER_ID + 1);
        String originalUsername = "\uD83D\uDE00".repeat(255);
        target.setUsername(originalUsername);
        doReturn(target).when(adminService).getById(ADMIN_ID);
        doReturn(true).when(adminService).updateById(target);
        doReturn(true).when(adminService).removeById(ADMIN_ID);

        adminService.removeAdmin(ADMIN_ID);

        assertThat(target.getUsername()).isEqualTo(originalUsername + "_del_41");
        verify(adminService).updateById(target);
        verify(adminService).removeById(ADMIN_ID);
    }

    private static Stream<Arguments> statusTransitions() {
        return Stream.of(
                Arguments.of(true, false, true),
                Arguments.of(true, true, false),
                Arguments.of(true, null, false),
                Arguments.of(false, false, false),
                Arguments.of(false, true, false),
                Arguments.of(false, null, false),
                Arguments.of(null, false, false),
                Arguments.of(null, true, false),
                Arguments.of(null, null, false));
    }

    private void stubQueryChain() {
        doAnswer(invocation -> new LambdaQueryChainWrapper<>(
                adminDao, Wrappers.lambdaQuery(AdminBo.class)))
                .when(adminService).lambdaQuery();
    }

    private void stubUpdateChain() {
        doAnswer(invocation -> new LambdaUpdateChainWrapper<>(
                adminDao, Wrappers.lambdaUpdate(AdminBo.class)))
                .when(adminService).lambdaUpdate();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private ArgumentCaptor<Wrapper<AdminBo>> wrapperCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(Wrapper.class);
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<AdminBo> asLambdaUpdate(Wrapper<AdminBo> wrapper) {
        assertThat(wrapper).isInstanceOf(LambdaUpdateWrapper.class);
        return (LambdaUpdateWrapper<AdminBo>) wrapper;
    }

    private AdminBo currentAdmin() {
        AdminBo admin = new AdminBo();
        admin.setId(ADMIN_ID);
        admin.setUserId(USER_ID);
        admin.setUsername("admin");
        admin.setPassword(PASSWORD_ENCODER.encode("Initial#123"));
        admin.setStatus(true);
        return admin;
    }
}
