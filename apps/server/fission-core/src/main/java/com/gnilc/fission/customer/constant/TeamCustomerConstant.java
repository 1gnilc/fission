package com.gnilc.fission.customer.constant;

/** Team Customer 领域常量。 */
public final class TeamCustomerConstant {
    /** Referral Relationship 支持的最大层级。 */
    public static final int MAX_REFERRAL_LEVEL = 3;

    /** 基础 Referral Tier。 */
    public static final String REFERRAL_TIER_REGULAR = "REGULAR";

    /** Gold Referral Tier。 */
    public static final String REFERRAL_TIER_GOLD = "GOLD";

    /** Platinum Referral Tier。 */
    public static final String REFERRAL_TIER_PLATINUM = "PLATINUM";

    /** Diamond Referral Tier。 */
    public static final String REFERRAL_TIER_DIAMOND = "DIAMOND";

    /** 禁止实例化 Team Customer 常量类。 */
    private TeamCustomerConstant() {
    }
}
