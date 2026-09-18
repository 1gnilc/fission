package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.ToString;

@Data
public class PaymentChannelDto {
    private String title;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String mchId;
    private String appId;
    private String collectionEndpoint;

    @ToString.Exclude
    private String collectionSecret;

    private String transferEndpoint;

    @ToString.Exclude
    private String transferSecret;

    private String collectionOrderQueryEndpoint;

    @ToString.Exclude
    private String collectionOrderQuerySecret;

    private String transferOrderQueryEndpoint;

    @ToString.Exclude
    private String transferOrderQuerySecret;

    private String mchBalanceQueryEndpoint;

    @ToString.Exclude
    private String mchBalanceQuerySecret;

    private String bankListQueryEndpoint;

    @ToString.Exclude
    private String bankListQuerySecret;

    private Integer priority;
    private Boolean enabled;
}
