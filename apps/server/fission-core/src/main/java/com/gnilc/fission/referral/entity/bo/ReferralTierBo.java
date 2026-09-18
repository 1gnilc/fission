package com.gnilc.fission.referral.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 黄金、铂金、钻石三个固定推荐奖励档位的持久化规则，普通档位为隐式默认值。 */
@Data
@TableName("nv_referral_tier")
public class ReferralTierBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 固定推荐奖励档位，取 GOLD、PLATINUM 或 DIAMOND。 */
    private String tier;
    /** 晋级要求的有效直接推荐人数，必须为正整数且随档位严格递增。 */
    private Integer threshold;
    /** 按充值平台入账金额计算的奖励百分比，最多两位小数、严格大于零且小于 100，并随档位严格递增。 */
    private BigDecimal rate;
    /** 推荐档位的固定顺序，GOLD、PLATINUM、DIAMOND 依次为 1、2、3。 */
    private Integer sortOrder;
}
