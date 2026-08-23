package com.gnilc.fission.setting.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.setting.entity.bo.SettingBo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Setting 持久化。 */
@Mapper
public interface SettingDao extends BaseMapper<SettingBo> {
    /** 按名称查询并锁定 Setting。 */
    SettingBo selectByNameForUpdate(@Param("name") String name);
}
