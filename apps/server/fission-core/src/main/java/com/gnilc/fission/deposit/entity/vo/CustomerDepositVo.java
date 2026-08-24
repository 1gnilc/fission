package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import lombok.Data;

import java.time.Instant;

/** Customer 可见的 Deposit 快照。 */
@Data
public class CustomerDepositVo {
    private String transactionNo;
    private String channelTitle;
    private String principal;
    private String gift;
    private String credit;
    private DepositStatus status;
    private Instant createTime;
    private Instant paidTime;
    private Boolean canContinue;
}
