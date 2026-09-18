package com.gnilc.fission.auth;

import com.gnilc.auth.authn.context.DefaultAccessPrincipal;
import com.gnilc.auth.authn.handler.AuthenticationResult;
import com.gnilc.auth.authn.servlet.context.ServletAuthenticationContext;
import com.gnilc.auth.authn.servlet.handler.ServletAuthenticationHandler;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.session.CustomerSessionManager;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 认证 Customer Bearer 访问令牌。
 */
@Component
public class CustomerSessionAuthenticationHandler implements ServletAuthenticationHandler {
    private static final String INVALID_ACCESS_TOKEN_MESSAGE = "system.auth.accessToken.invalid";
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final Pattern BEARER_VALUE_PATTERN = Pattern.compile("^Bearer\\s+(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BEARER_TOKEN_PATTERN = Pattern.compile("^Bearer\\s+(\\S+)$", Pattern.CASE_INSENSITIVE);

    private final CustomerSessionManager sessionManager;
    private final I18nMessageService i18nMessageService;
    private final LocaleResolver localeResolver;
    private final CustomerService customerService;

    /** 创建 Customer Session 认证处理器。 */
    public CustomerSessionAuthenticationHandler(
            CustomerSessionManager sessionManager,
            CustomerService customerService,
            I18nMessageService i18nMessageService,
            LocaleResolver localeResolver) {
        this.sessionManager = sessionManager;
        this.customerService = customerService;
        this.i18nMessageService = i18nMessageService;
        this.localeResolver = localeResolver;
    }

    /** 判断请求是否携带 Customer Access Token。 */
    @Override
    public boolean supports(ServletAuthenticationContext context) {
        // 宽松分流让本身份域的畸形 Bearer 值进入严格校验后失败，不能因格式错误绕回匿名。
        String credentials = resolveBearerCredentials(context.getRequest());
        return credentials != null && sessionManager.supportsAccessToken(credentials.trim());
    }

    /** 认证 Customer Access Token 和 Customer Account Status。 */
    @Override
    public AuthenticationResult authenticate(ServletAuthenticationContext context) {
        String accessToken = resolveBearerToken(context.getRequest());
        if (accessToken == null) {
            return invalidAccessToken(context);
        }
        Long userId = sessionManager.validateAccessToken(accessToken);
        if (userId == null) {
            return invalidAccessToken(context);
        }
        CustomerBo customer = customerService.getCustomerByUserId(userId);
        if (customer == null || !Boolean.TRUE.equals(customer.getStatus())) {
            sessionManager.cleanupUserSessions(userId);
            return invalidAccessToken(context);
        }
        return AuthenticationResult.authenticated(DefaultAccessPrincipal.of(userId));
    }

    /** 创建本地化的 Access Token 认证失败结果。 */
    private AuthenticationResult invalidAccessToken(ServletAuthenticationContext context) {
        return AuthenticationResult.failed(i18nMessageService.get(
                INVALID_ACCESS_TOKEN_MESSAGE,
                localeResolver.resolveLocale(context.getRequest())));
    }

    /** 读取 Bearer Scheme 后的原始凭据。 */
    private String resolveBearerCredentials(HttpServletRequest request) {
        String authorization = request.getHeader(AUTHORIZATION_HEADER);
        if (authorization == null) {
            return null;
        }
        Matcher matcher = BEARER_VALUE_PATTERN.matcher(authorization);
        return matcher.matches() ? matcher.group(1) : null;
    }

    /** 读取格式严格有效的 Bearer Token。 */
    private String resolveBearerToken(HttpServletRequest request) {
        String authorization = request.getHeader(AUTHORIZATION_HEADER);
        if (authorization == null) {
            return null;
        }
        Matcher matcher = BEARER_TOKEN_PATTERN.matcher(authorization);
        return matcher.matches() ? matcher.group(1) : null;
    }
}
