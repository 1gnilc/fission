package com.gnilc.novum.withdrawal.entity.vo;

import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;

import java.time.Instant;

/** Admin Withdrawal 聚合行。 */
@Data
public class AdminWithdrawalVo {
    private Long id;
    private Long customerId;
    private String dialCode;
    private String phone;
    private String nickname;
    private Long withdrawalAccountId;
    private String holder;
    private String accountNumber;
    private String bankCode;
    private String bankName;
    private String amount;
    private String fee;
    private String netAmount;
    private WithdrawalStatus status;
    private Instant createTime;
    private Instant reviewTime;
    private Instant paidTime;
    private String rejectionReason;
    private String adminRemark;
}
