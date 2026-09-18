package com.gnilc.fission.payment.entity.vo;

import lombok.Value;

/** 去除重复导入行后，本次银行导入的实际处理数量。 */
@Value
public class PaymentBankImportVo {
    /** 本批新建银行身份的数量。 */
    int createdCount;
    /** 向已有银行新增目标 Provider 路由映射的数量。 */
    int mergedCount;
    /** 已有银行和相同 Provider 路由映射均未改变的数量。 */
    int unchangedCount;
}
