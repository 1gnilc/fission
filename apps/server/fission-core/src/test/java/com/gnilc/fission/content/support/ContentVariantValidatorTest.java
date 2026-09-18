package com.gnilc.fission.content.support;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.entity.dto.ContentVariantDto;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** 以 Unicode 码点检验标题长度边界，并验证空白或超限标题在正文校验前被拒绝。 */
class ContentVariantValidatorTest {
    private ContentBodyHtmlProcessor bodyHtmlProcessor;
    private ContentVariantValidator validator;

    @BeforeEach
    void setUp() {
        bodyHtmlProcessor = mock(ContentBodyHtmlProcessor.class);
        validator = new ContentVariantValidator(bodyHtmlProcessor, messages());
    }

    @Test
    void acceptsExactly255SupplementaryUnicodeCodePointsWithoutChangingTheTitle() {
        String title = "😀".repeat(255);
        ContentVariantDto variant = variant(title, "<p>Body</p>");

        assertThatCode(() -> validator.validate(List.of(variant)))
                .doesNotThrowAnyException();

        assertThat(variant.getTitle()).isEqualTo(title);
        verify(bodyHtmlProcessor).validate("<p>Body</p>");
    }

    @Test
    void rejectsWhitespaceOnlyTitlesBeforeBodyValidation() {
        ContentVariantDto variant = variant(" \t\n ", "<p>Body</p>");

        assertThatThrownBy(() -> validator.validate(List.of(variant)))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Content title is required.");

        verifyNoInteractions(bodyHtmlProcessor);
    }

    @Test
    void rejectsTitlesOver255UnicodeCodePointsBeforeBodyValidation() {
        ContentVariantDto variant = variant("😀".repeat(256), "<p>Body</p>");

        assertThatThrownBy(() -> validator.validate(List.of(variant)))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Content title must not exceed 255 characters.");

        verifyNoInteractions(bodyHtmlProcessor);
    }

    private ContentVariantDto variant(String title, String body) {
        ContentVariantDto result = new ContentVariantDto();
        result.setLocale(ContentLocale.ENGLISH);
        result.setTitle(title);
        result.setBody(body);
        return result;
    }

    private I18nMessageService messages() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        return new I18nMessageService(source, "en-US");
    }
}
