package com.gnilc.fission.lottery.dao;

import com.gnilc.fission.lottery.entity.dto.LotteryPrizeDto;
import com.gnilc.fission.lottery.entity.vo.LotteryPrizeVo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface LotteryPrizeDao {
    @Select("SELECT tier, slot_count, amount FROM nv_lottery_prize WHERE round_id = #{roundId} ORDER BY tier")
    List<LotteryPrizeVo> list(Long roundId);

    @Delete("DELETE FROM nv_lottery_prize WHERE round_id = #{roundId}")
    int remove(Long roundId);

    @Insert("INSERT INTO nv_lottery_prize (round_id, tier, slot_count, amount) VALUES (#{roundId}, #{prize.tier}, #{prize.slotCount}, #{prize.amount})")
    int insert(@Param("roundId") Long roundId, @Param("prize") LotteryPrizeDto prize);
}
