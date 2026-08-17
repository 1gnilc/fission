package com.gnilc.novum.payment.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProviderCallbackLogPageDto extends PageParams {
    private String transactionNo;
}
