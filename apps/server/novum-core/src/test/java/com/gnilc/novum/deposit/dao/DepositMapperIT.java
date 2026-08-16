package com.gnilc.novum.deposit.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.novum.customer.dao.CustomerDao;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.novum.deposit.entity.vo.AdminDepositVo;
import com.gnilc.novum.support.SystemContainerContextInitializer;
import com.gnilc.novum.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class DepositMapperIT {
    @Autowired private CustomerDao customers;
    @Autowired private DepositDao deposits;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void adminQueriesApplyIdentityAmountAndHalfOpenTimeFilters() {
        CustomerBo customer = insertCustomer();
        long channelId = insertChannel();
        insertDeposit(customer, channelId);

        AdminDepositPageDto query = new AdminDepositPageDto();
        query.setDialCode("234");
        query.setPhone(customer.getPhone());
        query.setStatus(DepositStatus.PAID);
        query.setSource(DepositCompletionSource.ADMIN);
        query.setChannelId(channelId);
        query.setPrincipalMin(new BigDecimal("100.00"));
        query.setPrincipalMax(new BigDecimal("100.00"));
        query.setCreatedFrom(Instant.parse("2026-08-14T10:00:00Z"));
        query.setCreatedTo(Instant.parse("2026-08-14T10:00:01Z"));

        IPage<AdminDepositVo> page = deposits.selectAdminPage(Page.of(1, 20), query);

        assertThat(page.getRecords()).singleElement().satisfies(row -> {
            assertThat(row.getTxnId()).isEqualTo("MAPPER-DEPOSIT-1");
            assertThat(row.getPhone()).isEqualTo(customer.getPhone());
            assertThat(row.getPrincipal()).isEqualTo("100.00");
            assertThat(row.getSource()).isEqualTo(DepositCompletionSource.ADMIN);
        });
        AdminDepositDetailVo detail = deposits.selectAdminDetail("MAPPER-DEPOSIT-1");
        assertThat(detail.getAdminReason()).isEqualTo("Mapper completion");
        assertThat(detail.getCode()).isEqualTo("MAPPER");

        query.setCreatedTo(Instant.parse("2026-08-14T10:00:00Z"));
        assertThat(deposits.selectAdminPage(Page.of(1, 20), query).getRecords()).isEmpty();
    }

    private CustomerBo insertCustomer() {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(951_001L);
        customer.setDialCode("234");
        customer.setPhone("8051000001");
        customer.setPassword("hash");
        customer.setNickname("Mapper Customer");
        customer.setStatus(true);
        customer.setInvitationCode("510001");
        customer.setRegIp("127.0.0.1");
        assertThat(customers.insert(customer)).isEqualTo(1);
        return customer;
    }

    private long insertChannel() {
        jdbc.update("""
                INSERT INTO nv_deposit_channel (
                    del, create_time, title, name, gateway, code, secret,
                    min_amount, max_amount, status
                ) VALUES (0, UTC_TIMESTAMP(6), 'Mapper Channel', 'Mapper Deposit',
                          'https://provider.example.test/pay', 'MAPPER', 'secret',
                          100.00, 1000.00, 1)
                """);
        return jdbc.queryForObject(
                "SELECT id FROM nv_deposit_channel WHERE name = 'Mapper Deposit'",
                Long.class);
    }

    private void insertDeposit(CustomerBo customer, long channelId) {
        jdbc.update("""
                INSERT INTO nv_deposit (
                    create_time, customer_id, txn_id, channel_id, channel_title,
                    principal, gift, credit, status, paid_time
                ) VALUES ('2026-08-14 10:00:00', ?, 'MAPPER-DEPOSIT-1', ?,
                          'Mapper Channel', 100.00, 5.00, 105.00, 'PAID',
                          '2026-08-14 10:00:00')
                """, customer.getId(), channelId);
        long depositId = jdbc.queryForObject(
                "SELECT id FROM nv_deposit WHERE txn_id = 'MAPPER-DEPOSIT-1'",
                Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, deposit_id, txn_id, channel_id, status, pay_url,
                    redirect_url, callback_url, source, channel_title, channel_name,
                    gateway, code, secret, completion_time, admin_reason
                ) VALUES ('2026-08-14 10:00:00', ?, 'MAPPER-DEPOSIT-1', ?, 'COMPLETED',
                          'https://pay.example.test/1', 'https://mobile.example.test/fund',
                          'https://api.example.test/callback', 'ADMIN', 'Mapper Channel',
                          'Mapper Deposit', 'https://provider.example.test/pay', 'MAPPER',
                          'secret', '2026-08-14 10:00:00', 'Mapper completion')
                """, depositId, channelId);
    }
}
