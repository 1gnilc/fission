package com.gnilc.fission.payment.strategy.provider.mchmd5;

/** Provider I/O 前发现的 MCH-MD5 请求契约错误。 */
public class MchMd5RequestValidationException extends Exception {
    public MchMd5RequestValidationException(String diagnostic) {
        super(diagnostic);
    }

    public MchMd5RequestValidationException(
            String diagnostic,
            Throwable cause) {
        super(diagnostic, cause);
    }
}
