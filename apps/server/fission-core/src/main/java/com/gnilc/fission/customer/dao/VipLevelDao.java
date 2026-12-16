package com.gnilc.fission.customer.dao;

import com.gnilc.fission.customer.entity.VipLevelRule;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface VipLevelDao {
    String RULES = "SELECT vip_level, experience_threshold, vip_bonus_rate FROM nv_vip_level_rule ORDER BY vip_level";

    @Select(RULES)
    List<VipLevelRule> selectRules();

    @Select("SELECT vip_bonus_rate FROM nv_vip_level_rule WHERE vip_level = #{vipLevel}")
    BigDecimal selectBonusRate(@Param("vipLevel") int vipLevel);

    @Select(RULES + " FOR SHARE")
    List<VipLevelRule> selectRulesForPurchase();

    @Insert("""
            <script>
            INSERT INTO nv_vip_level_rule (vip_level, experience_threshold, vip_bonus_rate) VALUES
            <foreach collection="rules" item="rule" separator=",">
                (#{rule.vipLevel}, #{rule.experienceThreshold}, #{rule.vipBonusRate})
            </foreach>
            AS incoming ON DUPLICATE KEY UPDATE
                experience_threshold = incoming.experience_threshold,
                vip_bonus_rate = incoming.vip_bonus_rate
            </script>
            """)
    int saveRules(@Param("rules") List<VipLevelRule> rules);

    @Update("""
            UPDATE nv_customer c
            JOIN nv_vip_level_rule r ON r.experience_threshold <= c.vip_experience
            LEFT JOIN nv_vip_level_rule higher
              ON higher.vip_level = r.vip_level + 1 AND higher.experience_threshold <= c.vip_experience
            SET c.vip_level = r.vip_level, c.update_time = UTC_TIMESTAMP(6)
            WHERE c.del = 0 AND higher.vip_level IS NULL AND c.vip_level < r.vip_level
            """)
    int promoteEligibleCustomers();

    @Select("""
            SELECT vip_level, vip_experience FROM nv_customer
            WHERE id = #{customerId} AND del = 0 FOR UPDATE
            """)
    CustomerBo selectForPurchase(@Param("customerId") Long customerId);

    @Update("""
            UPDATE nv_customer
            SET vip_level = #{level}, vip_experience = #{experience},
                ever_purchased_product = 1, update_time = UTC_TIMESTAMP(6)
            WHERE id = #{customerId} AND del = 0
            """)
    int recordPurchase(@Param("customerId") Long customerId,
                       @Param("level") int level,
                       @Param("experience") BigDecimal experience);
}
