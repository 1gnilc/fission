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
    private String collectionEndpoint;

    @ToString.Exclude
    private String collectionSecret;

    private String transferEndpoint;

    @ToString.Exclude
    private String transferSecret;
    private Boolean enabled;
}
