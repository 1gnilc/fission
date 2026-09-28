package com.gnilc.fission.lottery.entity.dto;

import lombok.Data;

@Data
public class LotteryWinnerDto {
    private Long id;
    private Integer tier;
    private Long customerId;
    private String number;
    private String dialCode;
    private String phone;
}
