package com.gnilc.novum.context;

import com.gnilc.auth.authn.context.AccessPrincipal;
import com.gnilc.auth.authn.servlet.context.DefaultAccessPrincipalHolder;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/** 提供当前执行环境中的可信 Access Identity。 */
@Service
public class UserContextService {
    private final I18nMessageService i18nMessageService;

    /** 创建用户上下文服务。 */
    public UserContextService(I18nMessageService i18nMessageService) {
        this.i18nMessageService = i18nMessageService;
    }

    /** 获取当前已认证 RBAC User ID。 */
    public Long getUserId() {
        AccessPrincipal principal = DefaultAccessPrincipalHolder.getPrincipal();
        Preconditions.checkArgument(principal != null,
                i18nMessageService.get("system.auth.session.expired"));
        String identifier = principal.getIdentifier();
        Preconditions.checkArgument(StringUtils.isNotBlank(identifier),
                i18nMessageService.get("system.auth.session.expired"));
        return Long.valueOf(identifier);
    }
}
