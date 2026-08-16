package com.gnilc.novum.deposit.entity.dto;

import lombok.Data;

/** Deposit Channel 创建和完整更新输入。 */
@Data
public class DepositChannelDto {
    private String title;
    private String name;
    private String gateway;
    private String code;
    private String secret;
    private String minAmount;
    private String maxAmount;
    private Boolean status;
}
