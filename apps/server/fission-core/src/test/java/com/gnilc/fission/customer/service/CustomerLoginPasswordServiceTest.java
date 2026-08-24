package com.gnilc.fission.customer.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Customer Password Rule 与 BCrypt 行为测试。 */
class CustomerLoginPasswordServiceTest {
    private CustomerLoginPasswordService passwords;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        passwords = new CustomerLoginPasswordService(
                new I18nMessageService(source, "en-US"), new BCryptPasswordEncoder());
    }

    @Test
    void passwordRuleUsesUnicodeCodePointsWithoutChangingInput() {
        passwords.validate("Strong#1");
        passwords.validate("A#1" + "x".repeat(61));

        for (String password : new String[]{
                null, "Short#1", "password", "Strong 123#", "A#1" + "x".repeat(62)}) {
            assertThatThrownBy(() -> passwords.validate(password))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessageContaining("8 to 64 characters");
        }
    }

    @Test
    void encodingProducesFreshBcryptHashesThatMatchThePlaintext() {
        String first = passwords.encode("Strong#123");
        String second = passwords.encode("Strong#123");

        assertThat(first).isNotEqualTo(second);
        assertThat(passwords.matches("Strong#123", first)).isTrue();
        assertThat(passwords.matches("wrong", first)).isFalse();
    }
}
