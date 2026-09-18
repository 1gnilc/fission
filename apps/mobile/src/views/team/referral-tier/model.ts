import tierDiamondImage from '#/assets/images/my/tier-diamond.png';
import tierGoldImage from '#/assets/images/my/tier-gold.png';
import tierPlatinumImage from '#/assets/images/my/tier-platinum.png';

const REFERRAL_TIERS = ['gold', 'platinum', 'diamond'] as const;

/** 推荐等级说明页使用的非普通等级标识，采用小写路由值。 */
type ReferralTier = (typeof REFERRAL_TIERS)[number];

/** 推荐等级说明页所需的本地化消息键，不是等级执行规则。 */
interface TierDescription {
  /** 资格要求区域的标题消息键。 */
  applicationHeading: string;
  /** 等级权益说明消息键。 */
  benefit: string;
  /** 降级说明文案的消息键，仅用于页面说明。 */
  downgradeNote: string;
  /** 降级说明中目标等级的消息键。 */
  downgradeTarget: string;
  /** 当前等级名称的消息键。 */
  name: string;
}

const DEFAULT_REFERRAL_TIER: ReferralTier = 'gold';
const REFERRAL_TIER_ICONS: Record<ReferralTier, string> = {
  gold: tierGoldImage,
  platinum: tierPlatinumImage,
  diamond: tierDiamondImage,
};
const REFERRAL_TIER_DESCRIPTIONS: Record<ReferralTier, TierDescription> = {
  gold: {
    applicationHeading: 'team.referralTier.applicationRequirements',
    benefit: 'team.referralTier.goldBenefit',
    downgradeNote: 'team.referralTier.canceledDowngradeNote',
    downgradeTarget: 'team.referralTier.regularReferralTier',
    name: 'team.referralTier.gold',
  },
  platinum: {
    applicationHeading: 'team.referralTier.applicationRequirements',
    benefit: 'team.referralTier.limitedBenefit',
    downgradeNote: 'team.referralTier.revokedDowngradeNote',
    downgradeTarget: 'team.referralTier.goldReferralTier',
    name: 'team.referralTier.platinum',
  },
  diamond: {
    applicationHeading: 'team.referralTier.applicationRequirements',
    benefit: 'team.referralTier.limitedBenefit',
    downgradeNote: 'team.referralTier.revokedDowngradeNote',
    downgradeTarget: 'team.referralTier.platinum',
    name: 'team.referralTier.diamond',
  },
};

function isReferralTier(value: unknown): value is ReferralTier {
  return (
    typeof value === 'string' && REFERRAL_TIERS.some((tier) => tier === value)
  );
}

export {
  DEFAULT_REFERRAL_TIER,
  isReferralTier,
  REFERRAL_TIER_DESCRIPTIONS,
  REFERRAL_TIER_ICONS,
  REFERRAL_TIERS,
};
export type { ReferralTier };
