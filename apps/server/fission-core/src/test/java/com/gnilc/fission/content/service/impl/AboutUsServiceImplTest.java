package com.gnilc.fission.content.service.impl;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.dao.AboutUsVariantDao;
import com.gnilc.fission.content.entity.dto.AboutUsDto;
import com.gnilc.fission.content.entity.dto.AboutUsVariantDto;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import com.gnilc.fission.content.entity.vo.AboutUsVariantVo;
import com.gnilc.fission.content.support.ContentBodyHtmlProcessor;
import com.gnilc.fission.content.support.ContentLocaleResolver;
import com.gnilc.fission.content.support.ContentVariantValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 验证未配置单例返回 null、缺少首选语言回退英语，以及无效输入不能开始删除旧版本。 */
class AboutUsServiceImplTest {
    private ContentLocaleResolver localeResolver;
    private ContentVariantValidator variantValidator;
    private AboutUsVariantDao aboutUsVariantDao;
    private AboutUsServiceImpl service;

    @BeforeEach
    void setUp() {
        variantValidator = mock(ContentVariantValidator.class);
        localeResolver = mock(ContentLocaleResolver.class);
        aboutUsVariantDao = mock(AboutUsVariantDao.class);
        service = spy(new AboutUsServiceImpl(
                aboutUsVariantDao,
                variantValidator,
                localeResolver,
                mock(ContentBodyHtmlProcessor.class),
                mock(I18nMessageService.class)));
    }

    @Test
    void currentReturnsNullWhenTheSingletonHasNotBeenConfigured() {
        doReturn(List.of()).when(service).getVariants();

        assertThat(service.getCurrent(Locale.ENGLISH)).isNull();
    }

    @Test
    void currentFallsBackToEnglishWhenThePreferredVariantIsMissing() {
        AboutUsVariantVo english = new AboutUsVariantVo();
        english.setLocale(ContentLocale.ENGLISH);
        english.setBody("<p>About us</p>");
        doReturn(List.of(english)).when(service).getVariants();
        when(localeResolver.resolveLocale(Locale.forLanguageTag("yo-NG")))
                .thenReturn(ContentLocale.YORUBA);

        assertThat(service.getCurrent(Locale.forLanguageTag("yo-NG")).getBody())
                .isEqualTo("<p>About us</p>");
    }

    @Test
    void validationFailureDoesNotStartReplacingStoredVariants() {
        AboutUsVariantDto variant = new AboutUsVariantDto();
        variant.setLocale(ContentLocale.ENGLISH);
        variant.setBody("<p><br></p>");
        AboutUsDto dto = new AboutUsDto();
        dto.setVariants(List.of(variant));
        doThrow(new InvalidArgumentException("Content body is required."))
                .when(variantValidator).validateBodies(dto.getVariants());

        assertThatThrownBy(() -> service.updateAboutUs(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Content body is required.");

        verifyNoInteractions(aboutUsVariantDao);
    }
}
