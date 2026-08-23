package com.gnilc.fission.content.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.content.entity.bo.BannerBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BannerDao extends BaseMapper<BannerBo> {
}
