package com.gnilc.fission.referral.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/** 固定 managed Referral Reward Tier 持久化。 */
@Mapper
public interface ReferralTierDao extends BaseMapper<ReferralTierBo> {
    List<ReferralTierBo> selectManaged();

    List<ReferralTierBo> selectManagedForUpdate();
}
