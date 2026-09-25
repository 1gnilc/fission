package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.ToString;

@Data
public class PaymentChannelDto {
    private String title;
    private PaymentProvider provider;
    private String collectionChannelCode;
    private String transferChannelCode;
    private String mchId;
    private String appId;

    @ToString.Exclude
    private String collectionSecret;

    @ToString.Exclude
    private String transferSecret;

    @ToString.Exclude
    private String collectionOrderQuerySecret;

    @ToString.Exclude
    private String transferOrderQuerySecret;

    @ToString.Exclude
    private String mchBalanceQuerySecret;

    @ToString.Exclude
    private String bankListQuerySecret;

    private Integer priority;
    private Boolean enabled;
}
