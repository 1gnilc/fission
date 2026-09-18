package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 管理员变更客户运营统计分类的输入。 */
@Data
public class CustomerRealCustomerDto {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** 目标真实客户统计分类，必填；变更只改变当前及历史统计的归属，不改变登录或资金资格。 */
    private Boolean realCustomer;
}
