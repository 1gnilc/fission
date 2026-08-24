package com.gnilc.fission.payment.entity.vo;

import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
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
    private Integer httpStatus;
    private Boolean truncated;
}
