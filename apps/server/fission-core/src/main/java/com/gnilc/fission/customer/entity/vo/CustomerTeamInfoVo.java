package com.gnilc.fission.customer.entity.vo;

import lombok.Data;

/** Customer Administration Team 独立读取模型。 */
@Data
public class CustomerTeamInfoVo {
    private String invitationCode;
    private String referralTier;
    private Boolean autoTier;
    private Long qualifiedCount;
    private Long directRegistrationCount;
    private Long level1TeamCount;
    private Long level1EverDepositedCustomerCount;
    private Long level2TeamCount;
    private Long level2EverDepositedCustomerCount;
    private Long level3TeamCount;
    private Long level3EverDepositedCustomerCount;
}
