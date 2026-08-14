package com.gnilc.novum.customer.dao;

import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.support.SystemContainerContextInitializer;
import com.gnilc.novum.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class CustomerMapperIT {
    @Autowired private CustomerDao customers;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void customerMappingUsesUniqueIndexesAutoFillAndLogicalDelete() {
        CustomerBo customer = customer("2025550123", "123456", 9001L);
        customers.insert(customer);

        assertThat(customer.getId()).isNotNull();
        assertThat(customer.getCreateTime()).isNotNull();
        assertThat(customers.selectById(customer.getId()).getNickname()).isEqualTo("2025550123");
        assertThat(customers.selectById(Long.MAX_VALUE)).isNull();
        assertThatThrownBy(() -> customers.insert(customer("2025550123", "654321", 9002L)))
                .isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> customers.insert(customer("2125550123", "123456", 9003L)))
                .isInstanceOf(DuplicateKeyException.class);

        customers.deleteById(customer.getId());

        assertThat(customers.selectById(customer.getId())).isNull();
        assertThat(jdbc.queryForObject(
                "select del from nv_customer where id = ?", Integer.class, customer.getId())).isEqualTo(1);
    }

    @Test
    void balanceUpdatesApplyTheirConditionsAtomically() {
        CustomerBo customer = customer("2025550124", "123457", 9004L);
        customer.setBalance(new BigDecimal("5.00"));
        customers.insert(customer);

        assertThat(customers.increaseBalance(customer.getId(), new BigDecimal("-1.00"))).isZero();
        assertThat(customers.decreaseBalance(customer.getId(), new BigDecimal("6.00"))).isZero();
        assertThat(customers.increaseBalance(customer.getId(), new BigDecimal("2.50"))).isEqualTo(1);
        assertThat(customers.decreaseBalance(customer.getId(), new BigDecimal("7.50"))).isEqualTo(1);
        assertThat(customers.decreaseBalance(customer.getId(), new BigDecimal("0.01"))).isZero();
        assertThat(jdbc.queryForObject(
                "select balance from nv_customer where id = ?", BigDecimal.class, customer.getId()))
                .isEqualByComparingTo("0.00");
    }

    private CustomerBo customer(String phone, String invitationCode, Long userId) {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(userId);
        customer.setDialCode("1");
        customer.setPhone(phone);
        customer.setPassword("hash");
        customer.setNickname(phone);
        customer.setStatus(true);
        customer.setInvitationCode(invitationCode);
        customer.setRegIp("127.0.0.1");
        return customer;
    }
}
