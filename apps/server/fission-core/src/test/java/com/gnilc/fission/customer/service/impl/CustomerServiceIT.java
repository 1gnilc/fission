package com.gnilc.fission.customer.service.impl;

import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class CustomerServiceIT {
    @Autowired private CustomerDao customerDao;
    @Autowired private CustomerService customerService;

    @Test
    void queriesCustomersByEachPublicIdentityAndSupportsRowLocking() {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(99001L);
        customer.setDialCode("234");
        customer.setPhone("8099000001");
        customer.setPassword("hash");
        customer.setNickname("8099000001");
        customer.setStatus(true);
        customer.setInvitationCode("999991");
        customer.setRegIp("127.0.0.1");
        customerDao.insert(customer);

        assertThat(customerService.getCustomerByPhone("234", "8099000001").getId())
                .isEqualTo(customer.getId());
        assertThat(customerService.getCustomerByInvitationCode("999991").getId())
                .isEqualTo(customer.getId());
        assertThat(customerService.getCustomerByUserId(99001L).getId())
                .isEqualTo(customer.getId());
        assertThat(customerService.getCustomer(customer.getId()).getId())
                .isEqualTo(customer.getId());
        assertThat(customerService.getCustomer(customer.getId(), true).getId())
                .isEqualTo(customer.getId());
    }
}
