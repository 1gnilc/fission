package com.gnilc.fission.payment.entity.vo;

import lombok.Data;

import java.util.List;

@Data
public class PaymentBankVo {
    private Long id;
    private String name;
    private String bankCode;
    private List<Long> channelTags;
    private Boolean enabled;
}
