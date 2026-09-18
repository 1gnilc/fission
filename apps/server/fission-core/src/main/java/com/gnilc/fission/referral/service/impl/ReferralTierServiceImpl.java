package com.gnilc.fission.referral.service.impl;

import com.gnilc.common.utils.DecimalUtils;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.referral.dao.ReferralTierDao;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.referral.entity.dto.CustomerReferralTierDto;
import com.gnilc.fission.referral.entity.dto.ReferralTierGroupDto;
import com.gnilc.fission.referral.entity.dto.ReferralTierItemDto;
import com.gnilc.fission.referral.entity.vo.ReferralTierVo;
import com.gnilc.fission.referral.service.ReferralTierService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Referral Tier 持久化管理实现。 */
@Service
public class ReferralTierServiceImpl
        extends ServiceImpl<ReferralTierDao, ReferralTierBo>
        implements ReferralTierService {
    private static final List<String> MANAGED_TIERS = List.of(
            TeamCustomerConstant.REFERRAL_TIER_GOLD,
            TeamCustomerConstant.REFERRAL_TIER_PLATINUM,
            TeamCustomerConstant.REFERRAL_TIER_DIAMOND);
    private static final List<String> ALL_TIERS = List.of(
            TeamCustomerConstant.REFERRAL_TIER_REGULAR,
            TeamCustomerConstant.REFERRAL_TIER_GOLD,
            TeamCustomerConstant.REFERRAL_TIER_PLATINUM,
            TeamCustomerConstant.REFERRAL_TIER_DIAMOND);
    private final ReferralTierDao referralTierDao;
    private final CustomerService customerService;
    private final I18nMessageService i18nMessageService;

    public ReferralTierServiceImpl(
            ReferralTierDao referralTierDao,
            CustomerService customerService,
            I18nMessageService i18nMessageService) {
        this.referralTierDao = referralTierDao;
        this.customerService = customerService;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public List<ReferralTierBo> getManagedTiers() {
        List<ReferralTierBo> tiers = referralTierDao.selectManaged();
        requireFixedTiers(tiers);
        return List.copyOf(tiers);
    }

    @Override
    public List<ReferralTierVo> getTierRules() {
        ReferralTierVo regular = new ReferralTierVo();
        regular.setTier(TeamCustomerConstant.REFERRAL_TIER_REGULAR);
        regular.setThreshold(0);
        regular.setRate(BigDecimal.ZERO);
        List<ReferralTierVo> result = new java.util.ArrayList<>();
        result.add(regular);
        for (ReferralTierBo tier : getManagedTiers()) {
            result.add(toVo(tier));
        }
        return List.copyOf(result);
    }

    /** 先校验固定三档及严格递增规则，再按固定顺序锁定并原子更新整组；未变化的档位不重复写入。 */
    @Override
    @Transactional
    public void updateGroup(ReferralTierGroupDto dto) {
        List<ReferralTierItemDto> values = validateGroup(dto);
        List<ReferralTierBo> current = referralTierDao.selectManagedForUpdate();
        requireFixedTiers(current);
        for (int index = 0; index < current.size(); index++) {
            ReferralTierBo tier = current.get(index);
            ReferralTierItemDto value = values.get(index);
            BigDecimal rate = value.getRate();
            if (tier.getThreshold().equals(value.getThreshold())
                    && tier.getRate().compareTo(rate) == 0) {
                continue;
            }
            tier.setThreshold(value.getThreshold());
            tier.setRate(rate);
            Preconditions.checkError(referralTierDao.updateById(tier) == 1,
                    i18nMessageService.get("system.referral.tier.update.failed"));
        }
    }

    /** 锁定客户后设置人工档位并关闭自动晋级；手工指定与按资格自动晋级是不同操作。 */
    @Override
    @Transactional
    public void setCustomerTier(Long customerId, CustomerReferralTierDto dto) {
        Preconditions.checkArgument(dto != null && ALL_TIERS.contains(dto.getTier()),
                i18nMessageService.get("system.referral.tier.invalid"));
        CustomerBo customer = customerService.getCustomer(customerId, true);
        Preconditions.checkCondition(customer != null,
                i18nMessageService.get("system.customer.notFound"));
        customer.setReferralTier(dto.getTier());
        customer.setAutoTier(false);
        Preconditions.checkError(customerService.updateById(customer),
                i18nMessageService.get("system.referral.tier.update.failed"));
    }

    /** 锁定客户后按当前有效直推人数补足到可达最高档位并开启自动晋级，但不降低现有档位。 */
    @Override
    @Transactional
    public void enableAutomaticTier(Long customerId) {
        CustomerBo customer = customerService.getCustomer(customerId, true);
        Preconditions.checkCondition(customer != null,
                i18nMessageService.get("system.customer.notFound"));
        List<ReferralTierBo> managed = getManagedTiers();
        String target = highestQualified(customer.getQualifiedCount(), managed);
        if (ALL_TIERS.indexOf(target) > ALL_TIERS.indexOf(customer.getReferralTier())) {
            customer.setReferralTier(target);
        }
        customer.setAutoTier(true);
        Preconditions.checkError(customerService.updateById(customer),
                i18nMessageService.get("system.referral.tier.update.failed"));
    }

    private List<ReferralTierItemDto> validateGroup(ReferralTierGroupDto dto) {
        if (dto == null || dto.getTiers() == null || dto.getTiers().size() != 3) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.referral.tier.group.required"));
        }
        List<ReferralTierItemDto> tiers = dto.getTiers();
        int previousThreshold = 0;
        BigDecimal previousRate = BigDecimal.ZERO;
        for (int index = 0; index < tiers.size(); index++) {
            ReferralTierItemDto tier = tiers.get(index);
            int position = index + 1;
            Preconditions.checkArgument(tier != null,
                    i18nMessageService.get(
                            "system.referral.tier.item.required", position));
            Preconditions.checkArgument(
                    MANAGED_TIERS.get(index).equals(tier.getTier()),
                    i18nMessageService.get(
                            "system.referral.tier.item.order.invalid",
                            position,
                            MANAGED_TIERS.get(index)));
            Preconditions.checkArgument(tier.getThreshold() != null,
                    i18nMessageService.get(
                            "system.referral.tier.threshold.required",
                            position));
            Preconditions.checkArgument(tier.getThreshold() > 0,
                    i18nMessageService.get(
                            "system.referral.tier.threshold.positive",
                            position));
            Preconditions.checkArgument(
                    tier.getThreshold() > previousThreshold,
                    i18nMessageService.get(
                            "system.referral.tier.threshold.increasing",
                            position));
            Preconditions.checkArgument(tier.getRate() != null,
                    i18nMessageService.get(
                            "system.referral.tier.rate.required", position));
            Preconditions.checkArgument(
                    DecimalUtils.hasAtMostDecimalPlaces(tier.getRate()),
                    i18nMessageService.get(
                            "system.referral.tier.rate.scale.invalid",
                            position));
            BigDecimal rate = tier.getRate();
            Preconditions.checkArgument(
                    rate.compareTo(new BigDecimal("100.00")) < 0,
                    i18nMessageService.get(
                            "system.referral.tier.rate.maximum", position));
            Preconditions.checkArgument(rate.compareTo(previousRate) > 0,
                    i18nMessageService.get(
                            "system.referral.tier.rate.increasing", position));
            previousThreshold = tier.getThreshold();
            previousRate = rate;
        }
        return tiers;
    }

    private void requireFixedTiers(List<ReferralTierBo> tiers) {
        Preconditions.checkError(tiers != null && tiers.size() == 3,
                i18nMessageService.get("system.referral.tier.configuration.invalid"));
        for (int index = 0; index < tiers.size(); index++) {
            ReferralTierBo tier = tiers.get(index);
            Preconditions.checkError(tier != null
                            && MANAGED_TIERS.get(index).equals(tier.getTier())
                            && tier.getSortOrder() == index + 1,
                    i18nMessageService.get("system.referral.tier.configuration.invalid"));
        }
    }

    private String highestQualified(long qualifiedCount, List<ReferralTierBo> managed) {
        String result = TeamCustomerConstant.REFERRAL_TIER_REGULAR;
        for (ReferralTierBo tier : managed) {
            if (qualifiedCount >= tier.getThreshold()) {
                result = tier.getTier();
            }
        }
        return result;
    }

    private ReferralTierVo toVo(ReferralTierBo tier) {
        ReferralTierVo result = new ReferralTierVo();
        result.setTier(tier.getTier());
        result.setThreshold(tier.getThreshold());
        result.setRate(tier.getRate());
        return result;
    }
}
