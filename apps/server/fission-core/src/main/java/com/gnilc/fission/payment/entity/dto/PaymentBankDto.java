package com.gnilc.fission.payment.entity.dto;

import lombok.Data;

import java.util.List;

/** 管理员创建或完整更新银行及其 Provider 路由配置的输入。 */
@Data
public class PaymentBankDto {
    /** 必填银行名称，最多一百个 Unicode 码点，无首尾空白、控制或格式字符；内部空格仅允许 ASCII 空格。 */
    private String name;
    /** 完整替换的 Provider 路由列表，同一 Provider 不得重复；启用银行时至少配置一项，禁用时可空。 */
    private List<PaymentProviderBankCodeDto> providerBankCodes;
    /** 必填的银行启用状态。 */
    private Boolean enabled;
}
