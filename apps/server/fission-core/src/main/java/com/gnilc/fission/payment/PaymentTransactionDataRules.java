package com.gnilc.fission.payment;

import java.nio.charset.StandardCharsets;

/** 限定支付发起审计原文的 UTF-8 字节大小；超限必须失败，不能静默截断已审计内容。 */
public final class PaymentTransactionDataRules {
    public static final int MAX_BYTES = 64 * 1024;

    private PaymentTransactionDataRules() {
    }

    /** 请求正文必须非空且不超过 64 KiB，按 UTF-8 字节计数；字符数不能替代字节上限。 */
    public static void requireRequest(String data) {
        if (data == null
                || data.isEmpty()
                || data.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "Payment Transaction Request Data is invalid");
        }
    }

    /** 响应允许空正文以保留实际交换事实，但不能缺失或超过 64 KiB；正文的业务有效性由协议层判断。 */
    public static void requireResponse(String data) {
        if (data == null
                || data.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "Payment Transaction Response Data is invalid");
        }
    }
}
