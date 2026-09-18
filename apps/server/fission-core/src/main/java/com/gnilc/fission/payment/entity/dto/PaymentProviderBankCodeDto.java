package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

/** 银行的单个 Provider 路由配置输入。 */
@Data
public class PaymentProviderBankCodeDto {
    /** 必填的 Provider，同一银行输入列表中不得重复。 */
    private PaymentProvider provider;
    /** 必填的 Provider 银行代码，最多一百九十一个 Unicode 码点，无首尾空白；在同一 Provider 下必须唯一。 */
    private String bankCode;
}
