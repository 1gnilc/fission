package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import lombok.Data;

import java.time.Instant;

/** Admin Deposit 列表聚合行。 */
@Data
public class AdminDepositVo {
    private Long id;
    private String transactionNo;
    private Long customerId;
    private String dialCode;
    private String phone;
    private String nickname;
    private Long paymentChannelId;
    private String channelTitle;
    private String principal;
    private String gift;
    private String credit;
    private DepositStatus status;
    private PaymentCompletionSource source;
    private Instant createTime;
    private Instant paidTime;
}
