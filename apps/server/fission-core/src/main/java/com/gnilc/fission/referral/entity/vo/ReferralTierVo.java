package com.gnilc.fission.referral.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** 推荐奖励档位规则，包含阈值和奖励率均为零的普通档位。 */
@Data
public class ReferralTierVo {
    /** 推荐奖励档位编码：REGULAR、GOLD、PLATINUM 或 DIAMOND。 */
    private String tier;
    /** 晋级所需有效直接推荐人数；普通档位为零。 */
    private Integer threshold;

    /** 按充值平台入账金额计算的奖励百分比，最多两位小数；普通档位为零。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal rate;
}
