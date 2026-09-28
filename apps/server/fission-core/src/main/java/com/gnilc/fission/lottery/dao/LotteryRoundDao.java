package com.gnilc.fission.lottery.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.lottery.entity.bo.LotteryRoundBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LotteryRoundDao extends BaseMapper<LotteryRoundBo> {
}
