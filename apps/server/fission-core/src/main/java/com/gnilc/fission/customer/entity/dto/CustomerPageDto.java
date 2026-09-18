package com.gnilc.fission.customer.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 后台客户分页查询的可选筛选条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerPageDto extends PageParams {
    /** 精确匹配的国家电话区号；null 表示不按该字段筛选。 */
    private String dialCode;

    /** 精确匹配的本地手机号；null 表示不按该字段筛选。 */
    private String phone;

    /** 模糊匹配的客户昵称；未提供时不筛选。 */
    private String nickname;

    /** 精确匹配的账户启用状态；null 表示不筛选。 */
    private Boolean status;

    /** 精确匹配的当前真实客户统计分类；null 表示不筛选。 */
    private Boolean realCustomer;
}
