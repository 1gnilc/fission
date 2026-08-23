package com.gnilc.fission.content.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.content.entity.bo.NewsVariantBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NewsVariantDao extends BaseMapper<NewsVariantBo> {
}
