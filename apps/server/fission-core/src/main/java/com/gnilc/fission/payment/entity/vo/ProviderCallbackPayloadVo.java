package com.gnilc.fission.payment.entity.vo;

import lombok.Data;

@Data
public class ProviderCallbackPayloadVo {
    private Long id;
    private String payload;
    private String contentType;
    private Boolean truncated;
}
