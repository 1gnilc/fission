package com.gnilc.fission.customer.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 当前客户按推荐层级查询团队成员的输入。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TeamCustomerPageDto extends PageParams {
    /** 必填推荐层级，取 1、2、3。 */
    private Integer level;
}
