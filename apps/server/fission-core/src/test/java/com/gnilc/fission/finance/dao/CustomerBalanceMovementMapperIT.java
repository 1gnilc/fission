package com.gnilc.fission.finance.dao;

import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class CustomerBalanceMovementMapperIT {
    @Autowired private CustomerBalanceMovementDao balanceMovementDao;
    @Autowired private CustomerDao customerDao;

    @Test
    void guardedUpdateRequiresTheLockedBalanceSnapshotToMatch() {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(953_001L);
        customer.setDialCode("234");
        customer.setPhone("8053000001");
        customer.setPassword("hash");
        customer.setNickname("Movement Mapper Customer");
        customer.setStatus(true);
        customer.setInvitationCode("530001");
        customer.setRegIp("127.0.0.1");
        customer.setBalance(new BigDecimal("100.000000"));
        assertThat(customerDao.insert(customer)).isEqualTo(1);

        BigDecimal lockedBalance = balanceMovementDao.selectBalanceForUpdate(customer.getId());

        assertThat(lockedBalance).isEqualByComparingTo("100.000000");
        assertThat(balanceMovementDao.updateBalance(
                customer.getId(),
                new BigDecimal("99.000000"),
                new BigDecimal("101.000000"))).isZero();
        assertThat(balanceMovementDao.updateBalance(
                customer.getId(),
                lockedBalance,
                new BigDecimal("101.000000"))).isEqualTo(1);
        assertThat(balanceMovementDao.selectBalanceForUpdate(customer.getId()))
                .isEqualByComparingTo("101.000000");
    }
}
