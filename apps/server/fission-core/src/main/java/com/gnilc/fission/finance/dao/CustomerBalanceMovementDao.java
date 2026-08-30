package com.gnilc.fission.finance.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

/** Customer Balance Movement 的窄持久化 implementation。 */
@Mapper
public interface CustomerBalanceMovementDao {
    /** 锁定有效 Customer，并读取权威 Customer Balance 快照。 */
    BigDecimal selectBalanceForUpdate(@Param("customerId") Long customerId);

    /** 仅在变动前快照仍匹配时写入变动后 Customer Balance。 */
    int updateBalance(
            @Param("customerId") Long customerId,
            @Param("balanceBefore") BigDecimal balanceBefore,
            @Param("balanceAfter") BigDecimal balanceAfter);
}
