package com.gnilc.novum.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

/**
 * Customer Mapper。
 */
@Mapper
public interface CustomerDao extends BaseMapper<CustomerBo> {
    /** 原子增加 Customer 可用余额。 */
    int increaseBalance(@Param("customerId") Long customerId,
                        @Param("amount") BigDecimal amount);

    /** 原子扣减 Customer 可用余额。 */
    int decreaseBalance(@Param("customerId") Long customerId,
                        @Param("amount") BigDecimal amount);

    /** 更新 Customer Active Network 元数据。 */
    int updateActiveNetwork(
            @Param("customerId") Long customerId,
            @Param("activeIp") String activeIp,
            @Param("activeCountryCode") String activeCountryCode,
            @Param("activeRegion") String activeRegion,
            @Param("activeCity") String activeCity);
}
