package com.gnilc.fission.lottery.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.lottery.entity.bo.LotteryNumberBo;
import com.gnilc.fission.lottery.entity.dto.LotteryEntryPageDto;
import com.gnilc.fission.lottery.entity.vo.LotteryEntryVo;
import com.gnilc.fission.lottery.entity.vo.LotteryParticipantVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.Instant;

@Mapper
public interface LotteryNumberDao extends BaseMapper<LotteryNumberBo> {
    IPage<LotteryEntryVo> selectCustomerPage(IPage<?> page, @Param("customerId") Long customerId,
            @Param("query") LotteryEntryPageDto query, @Param("now") Instant now);

    IPage<LotteryParticipantVo> selectParticipants(IPage<?> page, @Param("roundId") Long roundId,
            @Param("phone") String phone);
}
