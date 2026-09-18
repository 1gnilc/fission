package com.gnilc.fission.payment.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 银行分页筛选；客户选项查询仅使用名称条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PaymentBankPageDto extends PageParams {
    /** 银行名称包含匹配；省略或空字符串时不限制。 */
    private String name;
    /** 管理员查询使用的银行合并标识精确筛选。 */
    private String symbol;
    /** 管理员查询使用的 Provider 银行代码精确筛选，可与 Provider 一起限定同一映射。 */
    private String bankCode;
    /** 管理员查询使用的 Provider 路由存在性筛选。 */
    private PaymentProvider provider;
}
