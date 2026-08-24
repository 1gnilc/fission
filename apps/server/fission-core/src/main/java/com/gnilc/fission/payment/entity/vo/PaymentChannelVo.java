package com.gnilc.fission.payment.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PaymentChannelVo {
    private Long id;
    private String title;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String mchId;
    private String collectionEndpoint;
    private String transferEndpoint;
    private Boolean enabled;
    private BigDecimal availableBalance;
}
