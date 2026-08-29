package com.gnilc.fission.customer.entity.bo;

import lombok.Data;

/** 一个 Customer 的 L1 直接注册人数聚合结果。 */
@Data
public class CustomerDirectRegistrationCount {
    /** 团队所属 Customer ID。 */
    private Long customerId;

    /** L1 直接注册人数。 */
    private Long directRegistrationCount;
}
