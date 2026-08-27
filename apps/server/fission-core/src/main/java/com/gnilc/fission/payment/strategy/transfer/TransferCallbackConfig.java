package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

/** 代付 Callback 验签所需的 Mch Snapshot，日志输出隐藏敏感字段。 */
@Value
public class TransferCallbackConfig {
    String mchId;
    String secret;

    @Override
    public String toString() {
        return "TransferCallbackConfig[mchId=[REDACTED], secret=[REDACTED]]";
    }
}
