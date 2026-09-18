package com.gnilc.fission.customer.dao;

import lombok.Data;

/** 一名客户的 L1 直接邀请注册人数聚合结果。 */
@Data
public class CustomerDirectRegistrationCount {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** L1 直接邀请注册人数，不按真实客户统计分类筛除。 */
    private Long directRegistrationCount;
}
