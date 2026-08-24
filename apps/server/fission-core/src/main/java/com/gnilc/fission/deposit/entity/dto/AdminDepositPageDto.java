package com.gnilc.fission.deposit.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

/** Admin Deposit 聚合分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminDepositPageDto extends PageParams {
    private String transactionNo;
    private String dialCode;
    private String phone;
    private DepositStatus status;
    private PaymentCompletionSource source;
    private Long paymentChannelId;
    private BigDecimal principalMin;
    private BigDecimal principalMax;
    private Instant createdFrom;
    private Instant createdTo;
    private Instant paidFrom;
    private Instant paidTo;
}
