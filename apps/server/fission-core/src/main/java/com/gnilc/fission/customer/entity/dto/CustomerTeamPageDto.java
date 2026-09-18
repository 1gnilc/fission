package com.gnilc.fission.customer.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 后台按指定客户和推荐层级查询团队成员的输入。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerTeamPageDto extends PageParams {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** 必填推荐层级，取 1、2、3。 */
    private Integer level;
}
