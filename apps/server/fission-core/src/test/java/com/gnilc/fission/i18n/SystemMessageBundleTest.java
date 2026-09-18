package com.gnilc.fission.i18n;

import com.gnilc.common.i18n.I18nMessageService;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证系统错误消息在受支持语言中可加载，业务错误无需依赖聊天中的翻译约定。 */
class SystemMessageBundleTest {

    @Test
    void loadsLocalizedSystemMessagesForSupportedLocales() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        I18nMessageService messages = new I18nMessageService(source, "en-US");

        assertThat(messages.get(
                "system.image.contentLength.tooLarge", Locale.forLanguageTag("ha-NG")))
                .isEqualTo("Girman hoto ba zai wuce 3 MiB ba.");
        assertThat(messages.get(
                "system.image.contentLength.tooLarge", Locale.forLanguageTag("yo-NG")))
                .isEqualTo("Iwọn aworan ko gbọdọ kọja 3 MiB.");
        assertThat(messages.get(
                "system.customer.login.invalidCredentials", Locale.forLanguageTag("ha-NG")))
                .isEqualTo("Lambar waya ko kalmar sirri ba daidai ba ce.");
        assertThat(messages.get(
                "system.customer.login.invalidCredentials", Locale.forLanguageTag("yo-NG")))
                .isEqualTo("Nọ́ńbà fóònù tàbí ọ̀rọ̀ aṣínà kò tọ́.");
        assertThat(messages.get(
                "system.withdrawal.transfer.attempt.inconsistent", Locale.SIMPLIFIED_CHINESE))
                .isEqualTo("提现转账处理数据不一致。");
        assertThat(messages.get(
                "system.withdrawal.eligibility.required", Locale.SIMPLIFIED_CHINESE))
                .isEqualTo("购买收益产品后才能提现。");
    }
}
