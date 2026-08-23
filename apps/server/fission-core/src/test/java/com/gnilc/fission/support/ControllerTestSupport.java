package com.gnilc.fission.support;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.common.i18n.I18nMessageService;
import org.springframework.context.support.ResourceBundleMessageSource;

/** Shared exception-envelope setup for isolated Controller tests. */
public final class ControllerTestSupport {
    private ControllerTestSupport() {
    }

    public static RestExceptionHandlingConfiguration.RestExceptionControllerAdvice
    exceptionAdvice() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasenames("i18n/common/messages", "i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        return new RestExceptionHandlingConfiguration.RestExceptionControllerAdvice(
                new I18nMessageService(source, "en-US"));
    }
}
