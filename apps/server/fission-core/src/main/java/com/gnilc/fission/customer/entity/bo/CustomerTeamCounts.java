package com.gnilc.fission.customer.entity.bo;

import lombok.Data;

/** Customer Administration Team 层级人数聚合结果。 */
@Data
public class CustomerTeamCounts {
    private Long level1TeamCount;
    private Long level1EverDepositedCustomerCount;
    private Long level2TeamCount;
    private Long level2EverDepositedCustomerCount;
    private Long level3TeamCount;
    private Long level3EverDepositedCustomerCount;
}
