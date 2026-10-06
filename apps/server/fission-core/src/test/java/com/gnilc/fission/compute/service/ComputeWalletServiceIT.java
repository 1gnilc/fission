package com.gnilc.fission.compute.service;

import com.gnilc.fission.compute.entity.dto.ComputeWalletTransferDto;
import com.gnilc.fission.compute.entity.dto.AdminComputeWalletPageDto;
import com.gnilc.fission.compute.entity.enums.ComputeWalletRecordType;
import com.gnilc.fission.compute.dao.ComputeWalletDao;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
class ComputeWalletServiceIT {
    @Autowired ComputeWalletService wallets;
    @Autowired ComputeWalletDao walletDao;
    @Autowired CustomerDao customerDao;
    @Autowired JdbcTemplate jdbc;
    @MockBean CustomerContextService customerContext;
    @MockBean CustomerPaymentPasswordService passwords;
    @MockBean Clock clock;
    private Long id;
    private String originalTiers;
    private String originalZone;

    @BeforeEach void setUp() {
        originalTiers = jdbc.queryForList("SELECT value FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", String.class).stream().findFirst().orElse(null);
        originalZone = jdbc.queryForList("SELECT value FROM nv_setting WHERE name = 'WORK_SCHEDULE_TIME_ZONE'", String.class).stream().findFirst().orElse(null);
        jdbc.update("INSERT INTO nv_setting (name, value) VALUES ('COMPUTE_WALLET_EARNING_TIERS', ?) ON DUPLICATE KEY UPDATE value = VALUES(value)", tiers("0.00", "1.00"));
        jdbc.update("INSERT INTO nv_setting (name, value) VALUES ('WORK_SCHEDULE_TIME_ZONE', 'Africa/Lagos') ON DUPLICATE KEY UPDATE value = VALUES(value)");
        CustomerBo customer = new CustomerBo();
        customer.setUserId(985001L); customer.setDialCode("234"); customer.setPhone("8059850001");
        customer.setPassword("hash"); customer.setNickname("Compute Wallet test"); customer.setStatus(true);
        customer.setInvitationCode("985001"); customer.setRegIp("127.0.0.1");
        customer.setBalance(new BigDecimal("10000.00"));
        customerDao.insert(customer); id = customer.getId();
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        when(passwords.verifyPaymentPassword(eq(id), anyString())).thenReturn(PasswordVerifyResult.CORRECT);
        at("2026-09-30T22:59:00Z");
    }
    @AfterEach void cleanUp() {
        if (id != null) {
            jdbc.update("DELETE FROM nv_compute_wallet_record WHERE customer_id = ?", id);
            jdbc.update("DELETE FROM nv_customer_ledger WHERE customer_id = ?", id);
            jdbc.update("DELETE FROM nv_customer WHERE id = ?", id);
        }
        if (originalTiers != null) jdbc.update("UPDATE nv_setting SET value = ? WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", originalTiers);
        else jdbc.update("DELETE FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'");
        if (originalZone != null) jdbc.update("UPDATE nv_setting SET value = ? WHERE name = 'WORK_SCHEDULE_TIME_ZONE'", originalZone);
        else jdbc.update("DELETE FROM nv_setting WHERE name = 'WORK_SCHEDULE_TIME_ZONE'");
    }
    @Test void catchesUpHistoricalMidnightsWithCompoundingAndNoDuplicateCredits() {
        wallets.store(amount("1000"));
        at("2026-10-01T11:00:00Z"); wallets.store(amount("500"));
        at("2026-10-02T11:00:00Z"); wallets.takeOut(amount("200"));
        at("2026-10-04T00:00:00Z"); wallets.settle(id); wallets.settle(id);
        assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("1351.73");
        assertThat(customerDao.selectById(id).getComputeEarningTotal()).isEqualByComparingTo("51.73");
        assertThat(jdbc.queryForList("SELECT amount FROM nv_compute_wallet_record WHERE customer_id = ? AND type = 'EARNING' ORDER BY settlement_date", BigDecimal.class, id))
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(new BigDecimal("10"), new BigDecimal("15.10"), new BigDecimal("13.25"), new BigDecimal("13.38"));
        var query = new AdminComputeWalletPageDto();
        query.setDialCode("234"); query.setPhone("8059850001"); query.setType(ComputeWalletRecordType.EARNING);
        var page = wallets.adminPage(query);
        assertThat(page.getList()).hasSize(4);
        assertThat(page.getList().get(0).getSettlementBalance()).isEqualByComparingTo("1338.35");
        assertThat(page.getList().get(0).getEarningRate()).isEqualByComparingTo("1.00");
        wallets.takeOut(amount("1351.73"));
        assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("0");
        assertThat(customerDao.selectById(id).getComputeEarningTotal()).isEqualByComparingTo("51.73");
    }
    @Test void schedulerFindsArrearsEvenAfterAllAvailableFundsWereTakenOut() {
        wallets.store(amount("1000"));
        at("2026-10-01T11:00:00Z"); wallets.takeOut(amount("1000"));
        at("2026-10-03T00:00:00Z");
        var date = java.time.LocalDate.of(2026, 10, 3);
        var midnight = Instant.parse("2026-10-02T23:00:00Z");
        assertThat(walletDao.dueCustomers(0, date, midnight)).contains(id);
        wallets.settle(id);
        assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("10.20");
        assertThat(walletDao.dueCustomers(0, date, midnight)).doesNotContain(id);
    }

    @Test void firstFundingEarnsAtNextLocalMidnightAndUsesCurrentRate() {
        wallets.store(amount("1000"));
        wallets.settle(id); assertThat(earningCount()).isZero();
        setTiers(tiers("0.00", "2.00"));
        at("2026-09-30T23:00:00Z"); wallets.settle(id);
        assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("1020");
        assertThat(earningCount()).isEqualTo(1);
    }
    @Test void catchUpSelectsWholeBalanceTiersForEachHistoricalDateIncludingExactThresholds() {
        setTiers("""
                [{"minimumBalance":"0.00","dailyEarningRate":"1.00"},{"minimumBalance":"1000.00","dailyEarningRate":"2.00"},{"minimumBalance":"1020.00","dailyEarningRate":"3.00"},{"minimumBalance":"1500.00","dailyEarningRate":"10.00"}]
                """.strip());
        wallets.store(amount("1000"));
        at("2026-10-03T00:00:00Z");
        wallets.store(amount("1000"));
        wallets.settle(id);
        wallets.settle(id);
        assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("2082.12");
        assertThat(customerDao.selectById(id).getComputeEarningTotal()).isEqualByComparingTo("82.12");
        assertThat(jdbc.queryForList("SELECT amount FROM nv_compute_wallet_record WHERE customer_id = ? AND type = 'EARNING' ORDER BY settlement_date", BigDecimal.class, id))
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(new BigDecimal("20.00"), new BigDecimal("30.60"), new BigDecimal("31.52"));
        assertThat(jdbc.queryForList("SELECT earning_rate FROM nv_compute_wallet_record WHERE customer_id = ? AND type = 'EARNING' ORDER BY settlement_date", BigDecimal.class, id))
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(new BigDecimal("2.00"), new BigDecimal("3.00"), new BigDecimal("3.00"));
    }

    @Test void emptyAndUnmatchedTiersCloseDatesWithoutReopeningAfterConfigurationChanges() {
        wallets.store(amount("1000"));
        setTiers(tiers("2000.00", "2.00"));
        at("2026-09-30T23:00:00Z"); wallets.settle(id);
        setTiers("[]");
        at("2026-10-01T23:00:00Z"); wallets.settle(id);
        setTiers(tiers("0.00", "50.00"));
        wallets.settle(id);
        assertThat(earningCount()).isEqualTo(2);
        assertThat(customerDao.selectById(id).getComputeEarningTotal()).isEqualByComparingTo("0");
        at("2026-10-02T23:00:00Z"); wallets.settle(id);
        assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("1500");
        assertThat(customerDao.selectById(id).getComputeEarningTotal()).isEqualByComparingTo("500");
        assertThat(jdbc.queryForList("SELECT earning_rate FROM nv_compute_wallet_record WHERE customer_id = ? AND type = 'EARNING' ORDER BY settlement_date", BigDecimal.class, id))
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("50.00"));
    }

    @Test void summaryUsesCurrentBalanceForTheDisplayedRateAndSelectedTier() {
        setTiers("""
                [{"minimumBalance":"1000.00","dailyEarningRate":"2.00"},{"minimumBalance":"1500.00","dailyEarningRate":"1.50"}]
                """.strip());
        wallets.store(amount("999.99"));
        when(customerContext.requireCurrentCustomer()).thenReturn(customerDao.selectById(id));
        assertThat(wallets.summary().getDailyEarningRate()).isEqualTo("0.00");
        assertThat(wallets.summary().getCurrentTierMinimumBalance()).isNull();
        wallets.store(amount("0.01"));
        when(customerContext.requireCurrentCustomer()).thenReturn(customerDao.selectById(id));
        assertThat(wallets.summary().getDailyEarningRate()).isEqualTo("2.00");
        assertThat(wallets.summary().getCurrentTierMinimumBalance()).isEqualTo("1000.00");
        wallets.store(amount("500"));
        when(customerContext.requireCurrentCustomer()).thenReturn(customerDao.selectById(id));
        assertThat(wallets.summary().getDailyEarningRate()).isEqualTo("1.50");
        assertThat(wallets.summary().getCurrentTierMinimumBalance()).isEqualTo("1500.00");
        assertThat(wallets.summary().getEarningTiers()).hasSize(2);
    }
    @Test void zeroRoundedDaysClosePermanentlyAndHalfCentRoundsUp() {
        wallets.store(amount("0.40"));
        at("2026-09-30T23:00:00Z"); wallets.settle(id);
        assertThat(earningCount()).isEqualTo(1);
        setTiers(tiers("0.00", "50.00"));
        wallets.settle(id);
        assertThat(customerDao.selectById(id).getComputeEarningTotal()).isEqualByComparingTo("0");
        setTiers(tiers("0.00", "1.00"));
        wallets.store(amount("0.10"));
        at("2026-10-01T23:00:00Z"); wallets.settle(id);
        assertThat(customerDao.selectById(id).getComputeEarningTotal()).isEqualByComparingTo("0.01");
    }
    @Test void failedFundingRollsBackWalletRecordAndBothBalances() {
        assertThatThrownBy(() -> wallets.store(amount("10001"))).isInstanceOf(RuntimeException.class);
        assertThat(customerDao.selectById(id).getBalance()).isEqualByComparingTo("10000");
        assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_compute_wallet_record WHERE customer_id = ?", Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_customer_ledger WHERE customer_id = ?", Integer.class, id)).isZero();
    }
    @Test void rejectsFractionalCentsAndFailedPasswordBeforeWriting() {
        assertThatThrownBy(() -> wallets.store(amount("1.001")))
                .isInstanceOf(com.gnilc.common.exception.InvalidArgumentException.class)
                .hasMessage("Enter a positive amount with at most two decimal places.");
        when(passwords.verifyPaymentPassword(eq(id), anyString())).thenReturn(PasswordVerifyResult.INCORRECT);
        assertThatThrownBy(() -> wallets.store(amount("1"))).isInstanceOf(RuntimeException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_compute_wallet_record WHERE customer_id = ?", Integer.class, id)).isZero();
    }
    @Test @Timeout(30) void concurrentTakeOutCannotSpendTheSameFundsTwice() throws Exception {
        wallets.store(amount("1000"));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> take = () -> {
            start.await();
            try { wallets.takeOut(amount("600")); return true; }
            catch (com.gnilc.common.exception.IllegalConditionException insufficient) { return false; }
        };
        try {
            Future<Boolean> first = pool.submit(take); Future<Boolean> second = pool.submit(take); start.countDown();
            assertThat(first.get(20, TimeUnit.SECONDS) ^ second.get(20, TimeUnit.SECONDS)).isTrue();
            assertThat(customerDao.selectById(id).getComputeWalletBalance()).isEqualByComparingTo("400");
            assertThat(customerDao.selectById(id).getBalance()).isEqualByComparingTo("9600");
        } finally { pool.shutdownNow(); }
    }
    private void setTiers(String value) {
        jdbc.update("UPDATE nv_setting SET value = ? WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", value);
    }
    private String tiers(String minimum, String rate) {
        return "[{\"minimumBalance\":\"" + minimum + "\",\"dailyEarningRate\":\"" + rate + "\"}]";
    }
    private int earningCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM nv_compute_wallet_record WHERE customer_id = ? AND type = 'EARNING'", Integer.class, id);
    }
    private void at(String time) { when(clock.instant()).thenReturn(Instant.parse(time)); }
    private ComputeWalletTransferDto amount(String value) {
        var dto = new ComputeWalletTransferDto(); dto.setAmount(new BigDecimal(value)); dto.setPaymentPassword("123456"); return dto;
    }
}
