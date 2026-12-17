package com.gnilc.fission.cashbonus.entity.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CashBonusAdminFriendVo extends CashBonusFriendVo {
    private Long customerId;
    private String dialCode;
    private boolean finalQualified;
}
