package com.gnilc.fission.cashbonus.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.cashbonus.entity.bo.CashBonusRewardBo;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusParticipantPageDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusRewardPageDto;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusAdminFriendVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusParticipantVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusRewardVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusSettingsVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusStatisticsVo;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;

@Mapper
public interface CashBonusDao {
    @Insert("""
            INSERT INTO nv_cash_bonus_participation(customer_id, create_time)
            VALUES (#{customerId}, UTC_TIMESTAMP(6))
            ON DUPLICATE KEY UPDATE customer_id = #{customerId}
            """)
    void join(@Param("customerId") Long customerId);

    @Insert("""
            INSERT INTO nv_cash_bonus_reward(customer_id, amount, create_time)
            VALUES (#{customerId}, #{amount}, UTC_TIMESTAMP(6))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertReward(CashBonusRewardBo reward);

    @Update("""
            UPDATE nv_cash_bonus_reward r
              JOIN nv_customer_ledger l ON l.id = #{ledgerId} AND l.customer_id = r.customer_id
               SET r.ledger_id = l.id, r.create_time = l.create_time
             WHERE r.id = #{id} AND r.ledger_id IS NULL
            """)
    int recordLedger(@Param("id") Long id, @Param("ledgerId") Long ledgerId);

    CashBonusParticipantVo participant(@Param("customerId") Long customerId,
                                       @Param("rules") CashBonusSettingsVo rules);

    IPage<CashBonusParticipantVo> participants(IPage<CashBonusParticipantVo> page,
            @Param("query") CashBonusParticipantPageDto query,
            @Param("rules") CashBonusSettingsVo rules);

    IPage<CashBonusRewardVo> rewards(IPage<CashBonusRewardVo> page,
                                     @Param("query") CashBonusRewardPageDto query);

    IPage<CashBonusAdminFriendVo> friends(IPage<CashBonusAdminFriendVo> page,
            @Param("customerId") Long customerId, @Param("rules") CashBonusSettingsVo rules,
            @Param("enabledOnly") boolean enabledOnly);

    int countEligible(@Param("rules") CashBonusSettingsVo rules);

    CashBonusStatisticsVo statistics(@Param("rules") CashBonusSettingsVo rules,
                                    @Param("from") Instant from, @Param("until") Instant until);
}
