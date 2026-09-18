package com.gnilc.fission.deposit.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import lombok.Data;

/** 客户发起充值后的业务状态及收银台导航结果。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DepositInitiateVo {
    /** 新建或已被并发回调完成的支付交易号。 */
    private String transactionNo;
    /** 返回时的充值业务状态。 */
    private DepositStatus status;
    /** 待付款时返回的收银台 HTTPS 地址；并发回调已完成充值时为 {@code null}。 */
    private String checkoutUrl;
}
