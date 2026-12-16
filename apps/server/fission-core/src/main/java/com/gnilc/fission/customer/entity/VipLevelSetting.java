package com.gnilc.fission.customer.entity;

import lombok.Data;

import java.util.List;

@Data
public class VipLevelSetting {
    private List<VipLevelRule> rules;
}
