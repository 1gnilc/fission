package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

@Data
public class TransferChannelOptionVo {
    private Long id;
    private String title;
    private PaymentProvider provider;
    private String providerChannelCode;
    private Boolean recommended;
}
