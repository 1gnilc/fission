package com.gnilc.fission.market.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.market.entity.bo.ProductOrderBo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface ProductOrderDao extends BaseMapper<ProductOrderBo> {
    String ACTIVE_ORDERS = """
            FROM nv_customer_product_order
            WHERE customer_id = #{customerId} AND product_id = #{productId}
              AND del = 0 AND start_time <= #{now} AND end_time > #{now}
            """;

    @Select("SELECT COUNT(*) " + ACTIVE_ORDERS)
    long countActiveOrders(
            @Param("customerId") Long customerId,
            @Param("productId") Long productId,
            @Param("now") Instant now);

    @Select("SELECT * " + ACTIVE_ORDERS + " ORDER BY id FOR UPDATE")
    List<ProductOrderBo> selectActiveOrdersForUpdate(
            @Param("customerId") Long customerId,
            @Param("productId") Long productId,
            @Param("now") Instant now);

    @Update("""
            UPDATE nv_customer_product_order
            SET completed_days = completed_days + 1,
                earned_amount = earned_amount + #{amount},
                earning_balance = earning_balance + #{amount},
                last_earning = #{amount},
                last_earning_date = #{workDate},
                update_time = UTC_TIMESTAMP(6)
            WHERE id = #{orderId} AND del = 0
              AND (last_earning_date IS NULL OR last_earning_date < #{workDate})
            """)
    int addEarning(
            @Param("orderId") Long orderId,
            @Param("workDate") LocalDate workDate,
            @Param("amount") BigDecimal amount);

    @Update("""
            UPDATE nv_customer_product_order
            SET earning_balance = earning_balance - #{amount},
                update_time = UTC_TIMESTAMP(6)
            WHERE id = #{orderId} AND customer_id = #{customerId} AND del = 0
              AND earning_balance >= #{amount}
            """)
    int decreaseEarningBalance(
            @Param("orderId") Long orderId,
            @Param("customerId") Long customerId,
            @Param("amount") BigDecimal amount);
}
