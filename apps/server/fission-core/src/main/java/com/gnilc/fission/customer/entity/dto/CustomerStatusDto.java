package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 管理员变更客户访问启用状态的输入。 */
@Data
public class CustomerStatusDto {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** 目标访问状态，必填；true 启用，false 停用并撤销客户会话，不中断资金记录或被动推荐处理。 */
    private Boolean status;
}
