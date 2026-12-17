package com.gnilc.fission.cashbonus.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CashBonusFriendPageDto extends PageParams {
    private Long customerId;
}
