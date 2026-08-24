package com.gnilc.fission.setting.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.setting.entity.bo.SettingLogBo;
import org.apache.ibatis.annotations.Mapper;

/** Setting Log 追加与查询持久化。 */
@Mapper
public interface SettingLogDao extends BaseMapper<SettingLogBo> {
}
