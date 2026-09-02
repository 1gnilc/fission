package com.gnilc.fission.deposit.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.fission.deposit.entity.vo.AdminDepositVo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class DepositMapperIT {
    @Autowired
    private CustomerDao customerDao;
    @Autowired
    private DepositDao depositDao;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void adminPageIncludesCreateAndPaidEndInstants() {
        CustomerBo customer = customer();
        customerDao.insert(customer);
        jdbc.update("""
                INSERT INTO nv_deposit (
                    create_time, customer_id, principal, gift,
                    paid_amount, status, paid_time
                ) VALUES (
                    '2026-08-28 01:02:03.123456', ?, 100.00, 0.00,
                    100.00, 'PAID', '2026-08-28 01:02:03.123456'
                )
                """, customer.getId());
        Long depositId = jdbc.queryForObject(
                "SELECT id FROM nv_deposit WHERE customer_id = ?",
                Long.class,
                customer.getId());
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no,
                    status, amount, initiated_at, callback_url, channel_title,
                    payment_channel_id, provider, app_id, mch_id,
                    endpoint, secret
                ) VALUES (
                    '2026-08-28 01:02:03.123456', 'DEPOSIT', ?, 'COLLECTION',
                    'PT20260828010203004000011', 'COMPLETED', 100.00,
                    '2026-08-28 01:02:03.000000',
                    'https://app.test/callback', 'Primary',
                    7, 'shpay', 'app-7', 'merchant-7',
                    'https://provider.test/collection', 'collection-secret'
                )
                """, depositId);
        Instant boundary = Instant.parse("2026-08-28T01:02:03.123456Z");
        AdminDepositPageDto query = new AdminDepositPageDto();
        query.setCreatedFrom(boundary);
        query.setCreatedTo(boundary);
        query.setPaidFrom(boundary);
        query.setPaidTo(boundary);

        IPage<AdminDepositVo> page = depositDao.selectAdminPage(
                Page.of(1, 20), query);

        assertThat(page.getRecords()).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(depositId);
            assertThat(row.getChannelTitle()).isEqualTo("Primary");
            assertThat(row.getProvider()).isEqualTo(PaymentProvider.SHPAY);
            assertThat(row.getAppId()).isEqualTo("app-7");
            assertThat(row.getProviderChannelCode()).isNull();
        });
    }

    private CustomerBo customer() {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(951_011L);
        customer.setDialCode("234");
        customer.setPhone("8051000011");
        customer.setPassword("hash");
        customer.setNickname("Deposit Mapper Customer");
        customer.setStatus(Boolean.TRUE);
        customer.setInvitationCode("510011");
        customer.setRegIp("127.0.0.1");
        return customer;
    }
}
