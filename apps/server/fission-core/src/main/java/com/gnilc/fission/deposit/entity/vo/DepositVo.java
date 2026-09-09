package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Deposit、所属 Customer 与付款渠道信息。 */
@Data
public class DepositVo {
    private Long id;
    private String transactionNo;
    private Long customerId;
    private String dialCode;
    private String phone;
    private String nickname;
    private Long paymentChannelId;
    private String channelTitle;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String appId;
    @FormatBigDecimal
    private BigDecimal principal;
    @FormatBigDecimal
    private BigDecimal gift;
    @FormatBigDecimal
    private BigDecimal paidAmount;
    @FormatBigDecimal
    private BigDecimal credit;
    private DepositStatus status;
    private PaymentCompletionSource source;
    private Instant createTime;
    private Instant paidTime;
}
