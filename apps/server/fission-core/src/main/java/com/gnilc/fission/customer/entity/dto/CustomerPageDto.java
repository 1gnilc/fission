package com.gnilc.fission.customer.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Customer 后台分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerPageDto extends PageParams {
    /** 精确匹配的国家电话区号。 */
    private String dialCode;

    /** 精确匹配的本地手机号。 */
    private String phone;

    /** 模糊匹配的 Customer 昵称。 */
    private String nickname;

    /** 精确匹配的 Customer Account Status。 */
    private Boolean status;

    /** 精确匹配是否为参与运营统计的真实 Customer。 */
    private Boolean realCustomer;
}
