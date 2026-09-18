package com.gnilc.fission.market.dao;

import com.gnilc.fission.market.entity.bo.ProductOrderBo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class ProductOrderMapperIT {
    @Autowired
    private ProductOrderDao orders;
    @Autowired
    private JdbcTemplate jdbc;

    /** 直接执行条件 UPDATE 验证受影响行数及余额结果；此场景按顺序调用，不声称模拟了多线程竞争。 */
    @Test
    void conditionalOrderQueriesAndBalanceUpdatesRemainAtomic() {
        jdbc.update("""
                INSERT INTO nv_customer (
                    del, create_time, user_id, dial_code, phone, password,
                    nickname, status, invitation_code, reg_ip,
                    reg_country_code, reg_region, reg_city
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 99001, '1', '2025550199', 'hash',
                    'Mapper Customer', 1, 'MAP001', '127.0.0.1',
                    'unknown', 'unknown', 'unknown'
                )
                """);
        Long customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '2025550199'", Long.class);
        jdbc.update("""
                INSERT INTO nv_product_category (del, create_time, name, code)
                VALUES (0, UTC_TIMESTAMP(6), 'Mapper Category', 'MAPPER')
                """);
        Long categoryId = jdbc.queryForObject(
                "SELECT id FROM nv_product_category WHERE code = 'MAPPER'", Long.class);
        jdbc.update("""
                INSERT INTO nv_product (
                    del, create_time, category_id, name, image,
                    period_days, amount, daily_earning_rate, level, status
                ) VALUES (
                    0, UTC_TIMESTAMP(6), ?, 'Mapper Product', 'images/mapper.png',
                    30, 100.00, 1.00, 1, 'ENABLED'
                )
                """, categoryId);
        Long productId = jdbc.queryForObject(
                "SELECT id FROM nv_product WHERE name = 'Mapper Product'", Long.class);

        ProductOrderBo order = new ProductOrderBo();
        order.setOrderNo("mapper-order");
        order.setCustomerId(customerId);
        order.setProductId(productId);
        order.setStartTime(Instant.parse("2026-08-14T00:00:00Z"));
        order.setEndTime(Instant.parse("2026-08-16T00:00:00Z"));
        order.setCompletedDays(0);
        order.setAmount(new BigDecimal("100.00"));
        order.setEarnedAmount(new BigDecimal("0.00"));
        order.setEarningBalance(new BigDecimal("0.00"));
        order.setLastEarning(new BigDecimal("0.00"));
        orders.insert(order);

        assertThat(orders.selectActiveOrder(
                customerId, productId, Instant.parse("2026-08-15T00:00:00Z")).getId())
                .isEqualTo(order.getId());
        assertThat(orders.selectActiveOrder(
                customerId, productId, Instant.parse("2026-08-16T00:00:00Z")))
                .isNull();

        LocalDate workDate = LocalDate.parse("2026-08-15");
        assertThat(orders.addEarning(order.getId(), workDate, new BigDecimal("1.00")))
                .isEqualTo(1);
        assertThat(orders.addEarning(order.getId(), workDate, new BigDecimal("1.00")))
                .isZero();
        assertThat(orders.addEarning(
                order.getId(), workDate.minusDays(1), new BigDecimal("1.00")))
                .isZero();
        // 金额足够也不能扣别人的订单；归属条件与余额条件共同留在同一条 UPDATE 内。
        assertThat(orders.decreaseEarningBalance(
                order.getId(), customerId + 1, new BigDecimal("0.40")))
                .isZero();
        assertThat(orders.decreaseEarningBalance(
                order.getId(), customerId, new BigDecimal("1.01")))
                .isZero();
        assertThat(orders.decreaseEarningBalance(
                order.getId(), customerId, new BigDecimal("0.40")))
                .isEqualTo(1);

        ProductOrderBo updated = orders.selectById(order.getId());
        assertThat(updated.getCompletedDays()).isEqualTo(1);
        assertThat(updated.getEarnedAmount()).isEqualByComparingTo("1.00");
        assertThat(updated.getEarningBalance()).isEqualByComparingTo("0.60");
        assertThat(updated.getLastEarning()).isEqualByComparingTo("1.00");
        assertThat(updated.getLastEarningDate()).isEqualTo(workDate);
    }
}
