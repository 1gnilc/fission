package com.gnilc.novum.payment.entity.vo;

import lombok.Data;

@Data
public class ProviderCallbackPayloadVo {
    private Long id;
    private String payload;
    private String contentType;
    private Boolean truncated;
}
