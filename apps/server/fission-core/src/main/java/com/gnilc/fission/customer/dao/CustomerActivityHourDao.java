package com.gnilc.fission.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.customer.entity.bo.CustomerActivityHourBo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;

/** Customer 小时活跃事实持久化。 */
@Mapper
public interface CustomerActivityHourDao extends BaseMapper<CustomerActivityHourBo> {
    /** 幂等记录指定 Customer 在一个 UTC 小时内的活跃事实。 */
    int insertIgnore(
            @Param("customerId") Long customerId,
            @Param("activeHour") Instant activeHour);
}
