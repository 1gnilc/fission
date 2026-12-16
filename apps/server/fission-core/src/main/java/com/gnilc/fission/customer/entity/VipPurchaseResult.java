package com.gnilc.fission.customer.entity;

import lombok.Value;

import java.math.BigDecimal;

@Value
public class VipPurchaseResult {
    int previousVipLevel;
    int vipLevel;
    BigDecimal vipExperience;
}
