package com.gnilc.fission.withdrawal.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.fission.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.fission.withdrawal.service.WithdrawalRecordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class WithdrawalMapperIT {
    private static final Set<WithdrawalStatus> PENDING_WORK_STATUSES = Set.of(
            WithdrawalStatus.PENDING,
            WithdrawalStatus.APPROVED,
            WithdrawalStatus.TRANSFER_INITIATING,
            WithdrawalStatus.TRANSFERRING,
            WithdrawalStatus.TRANSFER_RETRY_PENDING);

    @Autowired private CustomerDao customerDao;
    @Autowired private WithdrawalAccountDao withdrawalAccountDao;
    @Autowired private WithdrawalDao withdrawalDao;
    @Autowired private WithdrawalRecordService withdrawalRecordService;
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

        IPage<AdminWithdrawalVo> page = withdrawalDao.selectAdminPage(Page.of(1, 20), query);
        assertThat(page.getRecords()).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(withdrawalId);
            assertThat(row.getPaymentBankId()).isPositive();
            assertThat(row.getAccountNumber()).isEqualTo("1000000002");
            assertThat(row.getNetAmount()).isEqualByComparingTo("990");
        });
        assertThat(withdrawalDao.selectByIdForUpdate(withdrawalId).getStatus())
                .isEqualTo(WithdrawalStatus.PENDING);
        Instant reviewed = Instant.parse("2026-08-14T11:05:00Z");
        assertThat(withdrawalDao.transitionStatus(
                withdrawalId,
                WithdrawalStatus.PENDING,
                WithdrawalStatus.APPROVED,
                reviewed,
                null,
                null)).isEqualTo(1);
        assertThat(withdrawalDao.transitionStatus(
                withdrawalId,
                WithdrawalStatus.PENDING,
                WithdrawalStatus.REJECTED,
                reviewed,
                null,
                "too late")).isZero();
        assertThat(withdrawalDao.updateRemark(withdrawalId, "Reviewed")).isEqualTo(1);

        AdminWithdrawalDetailVo detail = withdrawalDao.selectAdminDetail(withdrawalId);
        assertThat(detail.getStatus()).isEqualTo(WithdrawalStatus.APPROVED);
        assertThat(detail.getReviewTime()).isEqualTo(reviewed);
        assertThat(detail.getRemark()).isEqualTo("Reviewed");
        assertThat(detail.getTerminationReason()).isNull();
        assertThat(withdrawalAccountDao.selectById(accountId).getAccountHolder())
                .isEqualTo("Mapper Customer");
    }

    @Test
    void adminPageFindsAWithdrawalByHistoricalPaymentTransactionNumber() {
        CustomerBo customer = insertCustomer();
        insertAccount(customer);
        long withdrawalId = insertWithdrawal(customer);
        insertTransferAttempt(
                withdrawalId,
                "PT20260814090000000000001",
                "FAILED");
        insertTransferAttempt(
                withdrawalId,
                "PT20260814100000000000002",
                "COMPLETED");
        AdminWithdrawalPageDto query = new AdminWithdrawalPageDto();
        query.setTransactionNo("PT20260814090000000000001");
        query.setAppliedFrom(Instant.parse("2026-08-14T11:00:00Z"));
        query.setAppliedTo(Instant.parse("2026-08-14T11:00:00Z"));

        IPage<AdminWithdrawalVo> page = withdrawalDao.selectAdminPage(
                Page.of(1, 20), query);

        assertThat(page.getRecords()).singleElement()
                .extracting(AdminWithdrawalVo::getId)
                .isEqualTo(withdrawalId);
    }

    @Test
    void pendingCountIncludesOnlyReviewAndTransferInProgressStatuses() {
        CustomerBo customer = insertCustomer();
        insertAccount(customer);
        for (WithdrawalStatus status : WithdrawalStatus.values()) {
            insertWithdrawal(customer, status);
        }

        long count = withdrawalRecordService.countByStatuses(PENDING_WORK_STATUSES);

        assertThat(count).isEqualTo(5L);
    }

    @Test
    void pendingCountIsZeroWhenNoPendingWithdrawalExists() {
        assertThat(withdrawalRecordService.countByStatuses(PENDING_WORK_STATUSES))
                .isZero();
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
        assertThat(customerDao.insert(customer)).isEqualTo(1);
        return customer;
    }

    private long insertAccount(CustomerBo customer) {
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    create_time, name, symbol, enabled
                ) VALUES (UTC_TIMESTAMP(6), 'Mapper Bank', 'MAPPERBANK', 1)
                """);
        Long paymentBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = 'MAPPERBANK'",
                Long.class);
        jdbc.update("""
                INSERT INTO nv_withdrawal_account (
                    create_time, customer_id, payment_bank_id,
                    account_holder, account_number
                ) VALUES (UTC_TIMESTAMP(6), ?, ?, 'Mapper Customer', '1000000002')
                """, customer.getId(), paymentBankId);
        return jdbc.queryForObject(
                "SELECT id FROM nv_withdrawal_account WHERE account_number = '1000000002'",
                Long.class);
    }

    private long insertWithdrawal(CustomerBo customer) {
        return insertWithdrawal(customer, WithdrawalStatus.PENDING);
    }

    private long insertWithdrawal(
            CustomerBo customer, WithdrawalStatus status) {
        Long paymentBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = 'MAPPERBANK'",
                Long.class);
        jdbc.update("""
                INSERT INTO nv_withdrawal (
                    create_time, customer_id, payment_bank_id,
                    account_holder, account_number, bank_name,
                    amount, fee, net_amount, status, termination_reason
                ) VALUES ('2026-08-14 11:00:00', ?, ?, 'Mapper Customer',
                          '1000000002', 'Mapper Bank',
                          1000.00, 10.00, 990.00, ?, ?)
                """, customer.getId(), paymentBankId, status.name(),
                status == WithdrawalStatus.TRANSFER_FAILED
                        ? "Test termination" : null);
        return jdbc.queryForObject(
                "SELECT id FROM nv_withdrawal WHERE customer_id = ? ORDER BY id DESC LIMIT 1",
                Long.class, customer.getId());
    }

    private void insertTransferAttempt(
            long withdrawalId,
            String transactionNo,
            String status) {
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no,
                    status, amount, initiated_at, callback_url,
                    payment_channel_id, channel_title, provider,
                    provider_channel_code, provider_bank_code, mch_id,
                    endpoint, secret
                ) VALUES (
                    '2026-08-14 11:00:00', 'WITHDRAWAL', ?, 'TRANSFER', ?,
                    ?, 990.00, '2026-08-14 11:00:00',
                    'https://app.test/callback', 7, 'Primary', 'nekpay',
                    '520', 'NGR044', 'merchant',
                    'https://provider.test/transfer', 'transfer-secret'
                )
                """, withdrawalId, transactionNo, status);
    }
}
