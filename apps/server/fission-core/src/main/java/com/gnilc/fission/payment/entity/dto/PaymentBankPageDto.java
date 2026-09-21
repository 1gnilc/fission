package com.gnilc.fission.payment.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Payment Bank 分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PaymentBankPageDto extends PageParams {
    private String name;
    private Boolean enabled;
    private String symbol;
    private String bankCode;
    private PaymentProvider provider;
}
