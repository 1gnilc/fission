package com.gnilc.novum.deposit.entity.vo;

import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import lombok.Data;

import java.time.Instant;

/** Admin Callback Log 摘要，不含原始 payload。 */
@Data
public class PaymentCallbackLogVo {
    private Long id;
    private Instant createTime;
    private String txnId;
    private PaymentCallbackResult result;
    private String message;
    private String clientIp;
    private Integer httpStatus;
    private Boolean truncated;
}
