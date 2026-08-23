package com.gnilc.fission.customer.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/** Customer 登录密码规则、编码和匹配。 */
@Service
public class CustomerLoginPasswordService {
    private final I18nMessageService i18nMessageService;
    private final BCryptPasswordEncoder passwordEncoder;

    /** 创建 Customer 登录密码服务。 */
    public CustomerLoginPasswordService(
            I18nMessageService i18nMessageService, BCryptPasswordEncoder passwordEncoder) {
        this.i18nMessageService = i18nMessageService;
        this.passwordEncoder = passwordEncoder;
    }

    /** 校验密码是否满足 Customer Password Rule。 */
    public void validate(String password) {
        int categories = 0;
        if (password != null) {
            categories += password.codePoints().anyMatch(Character::isUpperCase) ? 1 : 0;
            categories += password.codePoints().anyMatch(Character::isLowerCase) ? 1 : 0;
            categories += password.codePoints().anyMatch(Character::isDigit) ? 1 : 0;
            categories += password.codePoints().anyMatch(
                    codePoint -> !Character.isLetterOrDigit(codePoint)
                            && !Character.isWhitespace(codePoint)) ? 1 : 0;
        }
        int length = password == null ? 0 : password.codePointCount(0, password.length());
        Preconditions.checkArgument(length >= 8 && length <= 64
                        && password.codePoints().noneMatch(Character::isWhitespace)
                        && categories >= 3,
                i18nMessageService.get("system.customer.password.weak"));
    }

    /** 使用 BCrypt 编码已校验的 Customer 登录密码。 */
    public String encode(String password) {
        return passwordEncoder.encode(password);
    }

    /** 匹配 Customer 登录密码明文和 BCrypt 哈希。 */
    public boolean matches(String password, String encodedPassword) {
        return password != null && encodedPassword != null
                && passwordEncoder.matches(password, encodedPassword);
    }
}
