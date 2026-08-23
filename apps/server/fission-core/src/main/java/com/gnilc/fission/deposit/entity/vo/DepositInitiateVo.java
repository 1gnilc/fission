package com.gnilc.fission.deposit.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import lombok.Data;

/** Customer Deposit 发起结果。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DepositInitiateVo {
    private String transactionNo;
    private DepositStatus status;
    private String checkoutUrl;
}
