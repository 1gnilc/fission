package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 修改 Customer Agent Classification 的输入。 */
@Data
public class CustomerAgentDto {
    /** Customer ID。 */
    private Long customerId;

    /** 是否为代理 Customer。 */
    private Boolean agent;
}
