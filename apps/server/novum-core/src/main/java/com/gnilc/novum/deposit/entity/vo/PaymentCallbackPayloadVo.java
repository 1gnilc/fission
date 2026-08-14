package com.gnilc.novum.deposit.entity.vo;

import lombok.Data;

/** 单条 Callback Log 的受权原始 payload。 */
@Data
public class PaymentCallbackPayloadVo {
    private Long id;
    private String rawBody;
    private Boolean truncated;
}
