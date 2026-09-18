package com.gnilc.fission.payment.entity.dto;

import lombok.Data;

/** 银行批量导入的一行原始输入。 */
@Data
public class PaymentBankImportRowDto {
    /** 必填银行名称，最多一百个 Unicode 码点；服务端据此计算合并标识，保留原始展示名称。 */
    private String name;
    /** 必填的目标 Provider 银行路由代码，最多一百九十一个 Unicode 码点且无首尾空白。 */
    private String bankCode;
}
