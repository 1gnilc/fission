package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PaymentChannelVo {
    private Long id;
    private String title;
    private PaymentProvider provider;
    private String collectionChannelCode;
    private String transferChannelCode;
    private String mchId;
    private String appId;

    private Integer priority;
    private Boolean enabled;
    @FormatBigDecimal
    private BigDecimal availableBalance;
}
