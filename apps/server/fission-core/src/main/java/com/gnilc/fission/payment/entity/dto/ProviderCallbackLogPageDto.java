package com.gnilc.fission.payment.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProviderCallbackLogPageDto extends PageParams {
    private String transactionNo;
}
