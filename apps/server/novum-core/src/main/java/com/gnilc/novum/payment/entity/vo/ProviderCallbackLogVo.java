package com.gnilc.novum.payment.entity.vo;

import com.gnilc.novum.payment.entity.enums.ProviderCallbackLogResult;
import lombok.Data;

import java.time.Instant;

@Data
public class ProviderCallbackLogVo {
    private Long id;
    private Instant createTime;
    private String transactionNo;
    private String contentType;
    private ProviderCallbackLogResult result;
    private String message;
    private String clientIp;
    private Integer httpStatus;
    private Boolean truncated;
}
