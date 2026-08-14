package com.gnilc.novum.deposit.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.Instant;

/** Admin 可见的 Deposit Channel。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DepositChannelVo {
    private Long id;
    private Instant createTime;
    private Instant updateTime;
    private String title;
    private String name;
    private String gateway;
    private String code;
    private String secret;
    private String minAmount;
    private String maxAmount;
    private Boolean status;
}
