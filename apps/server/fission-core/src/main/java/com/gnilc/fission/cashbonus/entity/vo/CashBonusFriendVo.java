package com.gnilc.fission.cashbonus.entity.vo;

import lombok.Data;

@Data
public class CashBonusFriendVo {
    private String phone;
    private int vipLevel;
    private boolean enabled;
    private boolean qualified;
}
