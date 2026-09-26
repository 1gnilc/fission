package com.gnilc.fission.lottery.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.lottery.entity.bo.LotteryWinnerBo;
import com.gnilc.fission.lottery.entity.vo.LotteryWinnerVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface LotteryWinnerDao extends BaseMapper<LotteryWinnerBo> {
    @Select("""
            SELECT w.id, w.tier, n.id AS number, n.customer_id,
                   CASE WHEN n.customer_id IS NULL THEN n.dial_code ELSE c.dial_code END AS dial_code,
                   CASE WHEN n.customer_id IS NULL THEN n.phone ELSE c.phone END AS phone,
                   COALESCE(w.amount, p.amount) AS amount
            FROM nv_lottery_winner w
            JOIN nv_lottery_number n ON n.id = w.number_id AND n.round_id = w.round_id
            JOIN nv_lottery_prize p ON p.round_id = w.round_id AND p.tier = w.tier
            LEFT JOIN nv_customer c ON c.id = n.customer_id AND c.del = 0
            WHERE w.round_id = #{roundId}
            ORDER BY w.tier, w.id
            """)
    List<LotteryWinnerVo> list(Long roundId);
}
