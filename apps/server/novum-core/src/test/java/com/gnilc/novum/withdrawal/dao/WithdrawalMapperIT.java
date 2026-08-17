package com.gnilc.novum.withdrawal.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.novum.customer.dao.CustomerDao;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.support.SystemContainerContextInitializer;
import com.gnilc.novum.support.SystemTestApplication;
import com.gnilc.novum.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalVo;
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
class WithdrawalMapperIT {
    @Autowired private CustomerDao customers;
    @Autowired private WithdrawalAccountDao withdrawalAccounts;
    @Autowired private WithdrawalDao withdrawals;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void adminQueriesAndStateMutationsUseConfirmedRows() {
        CustomerBo customer = insertCustomer();
        long accountId = insertAccount(customer);
        long withdrawalId = insertWithdrawal(customer);

        AdminWithdrawalPageDto query = new AdminWithdrawalPageDto();
        query.setDialCode("234");
        query.setPhone(customer.getPhone());
        query.setStatus(WithdrawalStatus.PENDING);
        query.setAmountMin(new BigDecimal("1000.00"));
        query.setAmountMax(new BigDecimal("1000.00"));
        query.setAppliedFrom(Instant.parse("2026-08-14T11:00:00Z"));
        query.setAppliedTo(Instant.parse("2026-08-14T11:00:01Z"));

        IPage<AdminWithdrawalVo> page = withdrawals.selectAdminPage(Page.of(1, 20), query);
        assertThat(page.getRecords()).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(withdrawalId);
            assertThat(row.getAccountNumber()).isEqualTo("1000000002");
            assertThat(row.getNetAmount()).isEqualTo("990.00");
        });
        assertThat(withdrawals.selectByIdForUpdate(withdrawalId).getStatus())
                .isEqualTo(WithdrawalStatus.PENDING);
        Instant reviewed = Instant.parse("2026-08-14T11:05:00Z");
        assertThat(withdrawals.transitionStatus(
                withdrawalId,
                WithdrawalStatus.PENDING,
                WithdrawalStatus.APPROVED,
                reviewed,
                null,
                null)).isEqualTo(1);
        assertThat(withdrawals.transitionStatus(
                withdrawalId,
                WithdrawalStatus.PENDING,
                WithdrawalStatus.REJECTED,
                reviewed,
                null,
                "too late")).isZero();
        assertThat(withdrawals.updateRemark(withdrawalId, "Reviewed")).isEqualTo(1);

        AdminWithdrawalDetailVo detail = withdrawals.selectAdminDetail(withdrawalId);
        assertThat(detail.getStatus()).isEqualTo(WithdrawalStatus.APPROVED);
        assertThat(detail.getReviewTime()).isEqualTo(reviewed);
        assertThat(detail.getRemark()).isEqualTo("Reviewed");
        assertThat(detail.getProviderChannelCode()).isEqualTo("520");
        assertThat(withdrawalAccounts.selectById(accountId).getAccountHolder())
                .isEqualTo("Mapper Customer");
    }

    private CustomerBo insertCustomer() {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(951_002L);
        customer.setDialCode("234");
        customer.setPhone("8051000002");
        customer.setPassword("hash");
        customer.setNickname("Mapper Customer");
        customer.setStatus(true);
        customer.setInvitationCode("510002");
        customer.setRegIp("127.0.0.1");
        assertThat(customers.insert(customer)).isEqualTo(1);
        return customer;
    }

    private long insertAccount(CustomerBo customer) {
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    create_time, provider, provider_channel_code, name, bank_code, enabled
                ) VALUES (UTC_TIMESTAMP(6), 'nekpay', '520', 'Mapper Bank', 'MAPPER-BANK', 1)
                """);
        Long paymentBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE bank_code = 'MAPPER-BANK'",
                Long.class);
        jdbc.update("""
                INSERT INTO nv_withdrawal_account (
                    del, create_time, customer_id, payment_bank_id,
                    account_holder, account_number
                ) VALUES (0, UTC_TIMESTAMP(6), ?, ?, 'Mapper Customer', '1000000002')
                """, customer.getId(), paymentBankId);
        return jdbc.queryForObject(
                "SELECT id FROM nv_withdrawal_account WHERE account_number = '1000000002'",
                Long.class);
    }

    private long insertWithdrawal(CustomerBo customer) {
        jdbc.update("""
                INSERT INTO nv_withdrawal (
                    create_time, customer_id, provider, provider_channel_code,
                    account_holder, account_number, bank_code, bank_name,
                    amount, fee, net_amount, status
                ) VALUES ('2026-08-14 11:00:00', ?, 'nekpay', '520', 'Mapper Customer',
                          '1000000002', 'MAPPER-BANK', 'Mapper Bank',
                          1000.00, 10.00, 990.00, 'PENDING')
                """, customer.getId());
        return jdbc.queryForObject(
                "SELECT id FROM nv_withdrawal WHERE customer_id = ?",
                Long.class, customer.getId());
    }
}
