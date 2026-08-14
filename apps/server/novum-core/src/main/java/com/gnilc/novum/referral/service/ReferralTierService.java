package com.gnilc.novum.referral.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.referral.entity.bo.ReferralTierBo;
import com.gnilc.novum.referral.entity.dto.CustomerReferralTierDto;
import com.gnilc.novum.referral.entity.dto.ReferralTierGroupDto;
import com.gnilc.novum.referral.entity.vo.ReferralTierVo;

import java.util.List;

/** 固定 Referral Reward Tier 配置与 Customer progression 管理。 */
public interface ReferralTierService extends IService<ReferralTierBo> {
    List<ReferralTierBo> getManagedTiers();

    List<ReferralTierVo> getTierRules();

    void updateGroup(ReferralTierGroupDto dto);

    void setCustomerTier(Long customerId, CustomerReferralTierDto dto);

    void enableAutomaticTier(Long customerId);
}
