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

/** 产品订单查询及带业务条件的原子更新；返回行数由所属事务解释为成功或业务拒绝。 */
@Mapper
public interface ProductOrderDao extends BaseMapper<ProductOrderBo> {
    /** 查询尚未到期的现有订单；购买入口须先持有产品行锁，再检查并创建新订单。 */
    @Select("""
            SELECT * FROM nv_customer_product_order
            WHERE customer_id = #{customerId} AND product_id = #{productId}
              AND del = 0 AND end_time > #{now}
            ORDER BY id DESC LIMIT 1
            """)
    ProductOrderBo selectActiveOrder(
            @Param("customerId") Long customerId,
            @Param("productId") Long productId,
            @Param("now") Instant now);

    /** 仅在工作日期严格晚于上次领取日时累加收益；金额、资格和订单期限由调用方先行校验。 */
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

    /** 仅对指定客户且余额足够的订单扣减收益；产品流水与客户余额入账由调用方同事务完成。 */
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
