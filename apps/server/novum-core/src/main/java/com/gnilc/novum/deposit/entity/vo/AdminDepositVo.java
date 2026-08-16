package com.gnilc.novum.deposit.entity.vo;

import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import lombok.Data;

import java.time.Instant;

/** Admin Deposit 列表聚合行。 */
@Data
public class AdminDepositVo {
    private Long id;
    private String txnId;
    private Long customerId;
    private String dialCode;
    private String phone;
    private String nickname;
    private Long channelId;
    private String channelTitle;
    private String principal;
    private String gift;
    private String credit;
    private DepositStatus status;
    private DepositCompletionSource source;
    private Instant createTime;
    private Instant paidTime;
}
