import tierDiamondImage from '#/assets/images/my/tier-diamond.png';
import tierGoldImage from '#/assets/images/my/tier-gold.png';
import tierPlatinumImage from '#/assets/images/my/tier-platinum.png';

const REFERRAL_TIERS = ['gold', 'platinum', 'diamond'] as const;

type ReferralTier = (typeof REFERRAL_TIERS)[number];

interface TierDescription {
  applicationHeading: string;
  benefit: string;
  downgradeNote: string;
  downgradeTarget: string;
  name: string;
  rate: number;
  referrals: number;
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
    rate: 13,
    referrals: 3,
  },
  platinum: {
    applicationHeading: 'team.referralTier.applicationRequirements',
    benefit: 'team.referralTier.limitedBenefit',
    downgradeNote: 'team.referralTier.revokedDowngradeNote',
    downgradeTarget: 'team.referralTier.goldReferralTier',
    name: 'team.referralTier.platinum',
    rate: 16,
    referrals: 10,
  },
  diamond: {
    applicationHeading: 'team.referralTier.applicationRequirements',
    benefit: 'team.referralTier.limitedBenefit',
    downgradeNote: 'team.referralTier.revokedDowngradeNote',
    downgradeTarget: 'team.referralTier.platinum',
    name: 'team.referralTier.diamond',
    rate: 20,
    referrals: 20,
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
