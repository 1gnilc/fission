package com.gnilc.novum.deposit.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Admin Payment Callback Log 分页输入。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PaymentCallbackLogPageDto extends PageParams {
    private String txnId;
}
