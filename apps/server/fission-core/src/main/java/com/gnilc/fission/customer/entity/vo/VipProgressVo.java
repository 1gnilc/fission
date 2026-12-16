package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.customer.entity.VipLevelRule;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VipProgressVo {
    private Integer vipLevel;
    @FormatBigDecimal
    private BigDecimal vipExperience;
    private Integer nextVipLevel;
    @FormatBigDecimal
    private BigDecimal remainingExperience;
    private List<VipLevelRule> rules;
}
