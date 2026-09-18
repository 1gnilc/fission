package com.gnilc.fission.payment.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 查询一个确切支付交易下的回调日志分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProviderCallbackLogPageDto extends PageParams {
    /** 必填且格式有效的平台支付交易号，按原值精确匹配。 */
    private String transactionNo;
}
