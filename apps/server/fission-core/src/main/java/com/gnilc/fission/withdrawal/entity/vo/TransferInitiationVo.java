package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;

/** 代付尝试发起后的身份结果，不代表最终支付成功。 */
@Data
public class TransferInitiationVo {
    /** 本次代付尝试不可变的支付交易号。 */
    private String transactionNo;
    /** Provider 可信受理后返回的父交易编号；正常返回时非空。 */
    private String providerTransactionNo;
}
