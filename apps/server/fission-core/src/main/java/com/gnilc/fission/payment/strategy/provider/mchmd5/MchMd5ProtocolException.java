package com.gnilc.fission.payment.strategy.provider.mchmd5;

/** MCH-MD5 响应解析、验签、绑定或结果映射失败的内部异常。 */
public class MchMd5ProtocolException extends Exception {
    public MchMd5ProtocolException(String diagnostic) {
        super(diagnostic);
    }

    public MchMd5ProtocolException(String diagnostic, Throwable cause) {
        super(diagnostic, cause);
    }
}
