package com.gnilc.fission.customer.dao;

import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Customer 小时活跃事实 MySQL 合同测试。 */
@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class CustomerActivityHourMapperIT {
    @Autowired
    private CustomerActivityHourDao customerActivityHourDao;

    @Autowired
    private CustomerDao customerDao;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void recordsAtMostOneFactPerCustomerAndUtcHour() {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(991_001L);
        customer.setDialCode("234");
        customer.setPhone("8099100100");
        customer.setPassword("hash");
        customer.setNickname("Activity Mapper Customer");
        customer.setStatus(true);
        customer.setRealCustomer(true);
        customer.setInvitationCode("991001");
        customer.setRegIp("127.0.0.1");
        assertThat(customerDao.insert(customer)).isEqualTo(1);
        Long customerId = customer.getId();
        Instant hour = Instant.parse("2026-08-28T03:00:00Z");

        assertThat(customerActivityHourDao.insertIgnore(customerId, hour)).isEqualTo(1);
        assertThat(customerActivityHourDao.insertIgnore(customerId, hour)).isZero();
        assertThat(customerActivityHourDao.insertIgnore(
                customerId, Instant.parse("2026-08-28T04:00:00Z"))).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_customer_activity_hour
                 WHERE customer_id = ?
                """, Long.class, customerId)).isEqualTo(2L);
    }
}
