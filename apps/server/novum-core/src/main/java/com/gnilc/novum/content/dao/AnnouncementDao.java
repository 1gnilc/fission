package com.gnilc.novum.content.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.content.entity.bo.AnnouncementBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AnnouncementDao extends BaseMapper<AnnouncementBo> {
}
