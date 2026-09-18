package com.gnilc.fission.customer.constant;

/** 推荐关系支持深度与推荐奖励档位的固定业务编码。 */
public final class TeamCustomerConstant {
    /** 推荐关系允许的最大深度，固定为三层，即 L1 至 L3。 */
    public static final int MAX_REFERRAL_LEVEL = 3;

    /** 普通推荐奖励档位，固定编码 REGULAR，阈值和额外档位奖励率均为零。 */
    public static final String REFERRAL_TIER_REGULAR = "REGULAR";

    /** 黄金推荐奖励档位，固定编码 GOLD，为第一个可管理的晋级档位。 */
    public static final String REFERRAL_TIER_GOLD = "GOLD";

    /** 铂金推荐奖励档位，固定编码 PLATINUM，位于黄金和钻石之间。 */
    public static final String REFERRAL_TIER_PLATINUM = "PLATINUM";

    /** 钻石推荐奖励档位，固定编码 DIAMOND，为当前最高档位。 */
    public static final String REFERRAL_TIER_DIAMOND = "DIAMOND";

    /** 禁止实例化 Team Customer 常量类。 */
    private TeamCustomerConstant() {
    }
}
