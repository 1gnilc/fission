package com.gnilc.novum.payment.entity.dto;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.ToString;

@Data
public class PaymentChannelDto {
    private String title;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String mchId;
    private String collectionEndpoint;

    @ToString.Exclude
    private String collectionSecret;

    private String transferEndpoint;

    @ToString.Exclude
    private String transferSecret;
    private Boolean enabled;
}
