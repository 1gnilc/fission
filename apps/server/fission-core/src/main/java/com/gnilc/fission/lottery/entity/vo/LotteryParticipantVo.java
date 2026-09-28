package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;

@Data
public class LotteryParticipantVo {
    private Long customerId;
    private String dialCode;
    private String phone;
    private Long entryCount;
}
