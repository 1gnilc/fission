package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 为已审核或等待重试的提现选择通道并创建下一次代付尝试。 */
@Data
public class TransferInitiationDto {
    /** 必填的已启用支付通道 ID，其 Provider 必须具有当前收款银行的路由代码。 */
    private Long paymentChannelId;
}
