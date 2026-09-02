package com.gnilc.fission.finance.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.dto.AdminLedgerPageDto;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.entity.vo.AdminLedgerVo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
class CustomerBalanceMovementServiceIT {
    @Autowired private CustomerBalanceMovementService customerBalanceMovementService;
    @Autowired private CustomerLedgerQueryService customerLedgerQueryService;
    @Autowired private CustomerService customerService;
    @Autowired private CustomerDao customerDao;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbc;

    private final List<Long> createdCustomerIds = new ArrayList<>();

    @AfterEach
    void removeTestCustomers() {
        for (Long customerId : createdCustomerIds) {
            jdbc.update("DELETE FROM nv_customer_ledger WHERE customer_id = ?", customerId);
            jdbc.update("DELETE FROM nv_customer WHERE id = ?", customerId);
        }
    }

    @Test
    void companyRewardAtomicallyIncreasesBalanceAndAppendsLedgerEvidence() {
        CustomerBo customer = insertCustomer("8052000001", "520001", "100.000000");

        transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                customer.getId(),
                LedgerType.COMPANY_REWARD,
                new BigDecimal("25.50"),
                "ADMIN-REWARD-520001"));

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("125.500000");
        PageResult<AdminLedgerVo> ledger = findLedger(
                customer, "ADMIN-REWARD-520001");
        assertThat(ledger.getList()).singleElement().satisfies(entry -> {
            assertThat(entry.getType()).isEqualTo(LedgerType.COMPANY_REWARD);
            assertThat(entry.getDirection()).isEqualTo(LedgerDirection.INCOME);
            assertThat(entry.getAmount()).isEqualByComparingTo("25.500000");
            assertThat(entry.getBalanceBefore()).isEqualByComparingTo("100.000000");
            assertThat(entry.getBalanceAfter()).isEqualByComparingTo("125.500000");
            assertThat(entry.getRemark()).isNull();
        });
    }

    @Test
    void penaltyAtomicallyDecreasesBalanceAndAppendsLedgerEvidence() {
        CustomerBo customer = insertCustomer("8052000002", "520002", "100.000000");

        transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                customer.getId(),
                LedgerType.PENALTY,
                new BigDecimal("25.50"),
                "ADMIN-PENALTY-520002"));

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("74.500000");
        PageResult<AdminLedgerVo> ledger = findLedger(
                customer, "ADMIN-PENALTY-520002");
        assertThat(ledger.getList()).singleElement().satisfies(entry -> {
            assertThat(entry.getType()).isEqualTo(LedgerType.PENALTY);
            assertThat(entry.getDirection()).isEqualTo(LedgerDirection.EXPENSE);
            assertThat(entry.getAmount()).isEqualByComparingTo("25.500000");
            assertThat(entry.getBalanceBefore()).isEqualByComparingTo("100.000000");
            assertThat(entry.getBalanceAfter()).isEqualByComparingTo("74.500000");
        });
    }

    @ParameterizedTest(name = "{0} produces {1} evidence")
    @MethodSource("movementKinds")
    void everyMovementKindDerivesItsCanonicalDirection(
            LedgerType type,
            LedgerDirection expectedDirection,
            String expectedBalanceAfter) {
        int ordinal = type.ordinal();
        CustomerBo customer = insertCustomer(
                "80520001" + String.format("%02d", ordinal),
                "53" + String.format("%04d", ordinal),
                "100.000000");
        String reference = "DIRECTION-" + type;

        transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                customer.getId(), type, BigDecimal.ONE, reference));

        PageResult<AdminLedgerVo> ledger = findLedger(customer, reference);
        assertThat(ledger.getList()).singleElement().satisfies(entry -> {
            assertThat(entry.getDirection()).isEqualTo(expectedDirection);
            assertThat(entry.getBalanceAfter()).isEqualByComparingTo(expectedBalanceAfter);
        });
    }

    @Test
    void ledgerInsertFailureRollsBackTheBalanceSnapshot() {
        CustomerBo customer = insertCustomer("8052000003", "520003", "100.000000");
        String reference = "REJECT-LEDGER-520003";
        jdbc.execute("""
                CREATE TRIGGER reject_movement_ledger
                BEFORE INSERT ON nv_customer_ledger
                FOR EACH ROW
                BEGIN
                    IF NEW.ref = 'REJECT-LEDGER-520003' THEN
                        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'forced ledger failure';
                    END IF;
                END
                """);
        try {
            assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                    customer.getId(),
                    LedgerType.COMPANY_REWARD,
                    new BigDecimal("25.50"),
                    reference)))
                    .isInstanceOf(UnknownErrorException.class)
                    .hasMessage("The Customer balance could not be updated.");
        } finally {
            jdbc.execute("DROP TRIGGER reject_movement_ledger");
        }

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("100.000000");
        assertThat(findLedger(customer, reference).getList()).isEmpty();
    }

    @Test
    void callWithoutAnOwningTransactionIsRejectedBeforeAnyWrite() {
        CustomerBo customer = insertCustomer("8052000004", "520004", "100.000000");
        String reference = "NO-TRANSACTION-520004";

        assertThatThrownBy(() -> customerBalanceMovementService.apply(
                customer.getId(),
                LedgerType.COMPANY_REWARD,
                BigDecimal.ONE,
                reference))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("100.000000");
        assertThat(findLedger(customer, reference).getList()).isEmpty();
    }

    @Test
    @Timeout(60)
    void concurrentMovementsOnOneCustomerFormOneContinuousLedgerChain() throws Exception {
        CustomerBo customer = insertCustomer("8052000005", "520005", "100.000000");
        int movementCount = 12;
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int index = 0; index < movementCount; index++) {
                int movementIndex = index;
                futures.add(executor.submit(() -> transactionTemplate.executeWithoutResult(
                        ignored -> customerBalanceMovementService.apply(
                                customer.getId(),
                                LedgerType.COMPANY_REWARD,
                                BigDecimal.ONE,
                                "CONCURRENT-520005-" + movementIndex))));
            }
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("112.000000");
        List<AdminLedgerVo> entries = findLedger(customer, null).getList().stream()
                .sorted(Comparator.comparing(AdminLedgerVo::getId))
                .toList();
        assertThat(entries).hasSize(movementCount);
        BigDecimal expectedBefore = new BigDecimal("100.000000");
        for (AdminLedgerVo entry : entries) {
            assertThat(entry.getBalanceBefore()).isEqualByComparingTo(expectedBefore);
            expectedBefore = expectedBefore.add(BigDecimal.ONE);
            assertThat(entry.getBalanceAfter()).isEqualByComparingTo(expectedBefore);
        }
    }

    @Test
    @Timeout(60)
    void movementsOnDifferentCustomersDoNotShareAGlobalLock() throws Exception {
        CustomerBo firstCustomer = insertCustomer(
                "8052000006", "520006", "100.000000");
        CustomerBo secondCustomer = insertCustomer(
                "8052000007", "520007", "200.000000");
        CountDownLatch firstMovementApplied = new CountDownLatch(1);
        CountDownLatch secondMovementApplied = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> transactionTemplate.executeWithoutResult(ignored -> {
                customerBalanceMovementService.apply(
                        firstCustomer.getId(),
                        LedgerType.COMPANY_REWARD,
                        BigDecimal.ONE,
                        "PARALLEL-FIRST-520006");
                firstMovementApplied.countDown();
                await(secondMovementApplied);
            }));
            Future<?> second = executor.submit(() -> {
                await(firstMovementApplied);
                transactionTemplate.executeWithoutResult(ignored -> {
                    customerBalanceMovementService.apply(
                            secondCustomer.getId(),
                            LedgerType.COMPANY_REWARD,
                            BigDecimal.ONE,
                            "PARALLEL-SECOND-520007");
                    secondMovementApplied.countDown();
                });
            });
            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertThat(customerService.getCustomer(firstCustomer.getId()).getBalance())
                .isEqualByComparingTo("101.000000");
        assertThat(customerService.getCustomer(secondCustomer.getId()).getBalance())
                .isEqualByComparingTo("201.000000");
    }

    @ParameterizedTest(name = "invalid facts are rejected: type={0}, amount={1}, reference={2}")
    @MethodSource("invalidMovementFacts")
    void invalidMovementFactsLeaveTheSnapshotAndLedgerUnchanged(
            LedgerType type,
            BigDecimal amount,
            String reference) {
        CustomerBo customer = insertCustomer("8052000008", "520008", "100.000000");

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                customer.getId(), type, amount, reference)))
                .isInstanceOf(InvalidArgumentException.class);

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("100.000000");
        assertThat(findLedger(customer, null).getList()).isEmpty();
    }

    @ParameterizedTest(name = "{0} retains its insufficient-balance message")
    @MethodSource("insufficientMovementMessages")
    void insufficientExpenseLeavesTheSnapshotAndLedgerUnchanged(
            LedgerType type,
            String expectedMessage) {
        CustomerBo customer = insertCustomer("8052000009", "520009", "100.000000");
        String reference = "INSUFFICIENT-" + type;

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                customer.getId(),
                type,
                new BigDecimal("100.000001"),
                reference)))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage(expectedMessage);

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("100.000000");
        assertThat(findLedger(customer, reference).getList()).isEmpty();
    }

    @Test
    void incomeThatExceedsTheStorageRangeLeavesNoWrites() {
        CustomerBo customer = insertCustomer(
                "8052000010", "520010", "99999999999999999.999999");
        String reference = "OVERFLOW-520010";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                customer.getId(),
                LedgerType.COMPANY_REWARD,
                new BigDecimal("0.000001"),
                reference)))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The Customer balance limit would be exceeded.");

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("99999999999999999.999999");
        assertThat(findLedger(customer, reference).getList()).isEmpty();
    }

    @Test
    void sequentialMovementsInOneTransactionUseTheLatestSnapshot() {
        CustomerBo customer = insertCustomer("8052000011", "520011", "100.000000");

        transactionTemplate.executeWithoutResult(ignored -> {
            customerBalanceMovementService.apply(
                    customer.getId(),
                    LedgerType.COMPANY_REWARD,
                    new BigDecimal("10.00"),
                    "SEQUENTIAL-INCOME-520011");
            customerBalanceMovementService.apply(
                    customer.getId(),
                    LedgerType.PENALTY,
                    new BigDecimal("3.00"),
                    "SEQUENTIAL-EXPENSE-520011");
        });

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("107.000000");
        List<AdminLedgerVo> entries = findLedger(customer, null).getList().stream()
                .sorted(Comparator.comparing(AdminLedgerVo::getId))
                .toList();
        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).getBalanceBefore()).isEqualByComparingTo("100.000000");
        assertThat(entries.get(0).getBalanceAfter()).isEqualByComparingTo("110.000000");
        assertThat(entries.get(1).getBalanceBefore()).isEqualByComparingTo("110.000000");
        assertThat(entries.get(1).getBalanceAfter()).isEqualByComparingTo("107.000000");
    }

    @Test
    void missingCustomerIsRejectedWithoutLedgerEvidence() {
        String reference = "MISSING-CUSTOMER-520012";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                Long.MAX_VALUE,
                LedgerType.COMPANY_REWARD,
                BigDecimal.ONE,
                reference)))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Customer was not found.");

        assertThat(findLedger(reference).getList()).isEmpty();
    }

    @Test
    void invalidStoredBalanceIsRejectedWithoutLedgerEvidence() {
        CustomerBo customer = insertCustomer("8052000012", "520012", "-1.000000");
        String reference = "INVALID-STORED-BALANCE-520012";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(ignored -> customerBalanceMovementService.apply(
                customer.getId(),
                LedgerType.COMPANY_REWARD,
                BigDecimal.ONE,
                reference)))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("The Customer balance is invalid.");

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("-1.000000");
        assertThat(findLedger(customer, reference).getList()).isEmpty();
    }

    @Test
    void laterWorkflowFailureRollsBackACompletedMovement() {
        CustomerBo customer = insertCustomer("8052000013", "520013", "100.000000");
        String reference = "OUTER-ROLLBACK-520013";

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(ignored -> {
            customerBalanceMovementService.apply(
                    customer.getId(),
                    LedgerType.COMPANY_REWARD,
                    BigDecimal.ONE,
                    reference);
            throw new IllegalStateException("later workflow failure");
        })).isInstanceOf(IllegalStateException.class)
                .hasMessage("later workflow failure");

        assertThat(customerService.getCustomer(customer.getId()).getBalance())
                .isEqualByComparingTo("100.000000");
        assertThat(findLedger(customer, reference).getList()).isEmpty();
    }

    private static Stream<Arguments> movementKinds() {
        return Stream.of(
                Arguments.of(LedgerType.COMPANY_REWARD, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.DEPOSIT, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.DEPOSIT_GIFT, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.WITHDRAWAL_HOLD, LedgerDirection.EXPENSE, "99.000000"),
                Arguments.of(LedgerType.WITHDRAWAL_RELEASE, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.PENALTY, LedgerDirection.EXPENSE, "99.000000"),
                Arguments.of(LedgerType.REGISTRATION_GIFT, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.WORK_EARNING, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.REFERRAL_LEVEL_REWARD, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.REFERRAL_TIER_REWARD, LedgerDirection.INCOME, "101.000000"),
                Arguments.of(LedgerType.PRODUCT_PURCHASE, LedgerDirection.EXPENSE, "99.000000"),
                Arguments.of(
                        LedgerType.PRODUCT_EARNING_TRANSFER,
                        LedgerDirection.INCOME,
                        "101.000000"));
    }

    private static Stream<Arguments> invalidMovementFacts() {
        return Stream.of(
                Arguments.of(null, BigDecimal.ONE, "INVALID-TYPE"),
                Arguments.of(LedgerType.COMPANY_REWARD, null, "INVALID-NULL-AMOUNT"),
                Arguments.of(LedgerType.COMPANY_REWARD, BigDecimal.ZERO, "INVALID-ZERO"),
                Arguments.of(LedgerType.COMPANY_REWARD, new BigDecimal("-0.01"), "INVALID-NEGATIVE"),
                Arguments.of(
                        LedgerType.COMPANY_REWARD,
                        new BigDecimal("1.0000001"),
                        "INVALID-SCALE"),
                Arguments.of(
                        LedgerType.COMPANY_REWARD,
                        new BigDecimal("100000000000000000"),
                        "INVALID-RANGE"),
                Arguments.of(LedgerType.COMPANY_REWARD, BigDecimal.ONE, ""),
                Arguments.of(LedgerType.COMPANY_REWARD, BigDecimal.ONE, "R".repeat(65)));
    }

    private static Stream<Arguments> insufficientMovementMessages() {
        return Stream.of(
                Arguments.of(
                        LedgerType.PENALTY,
                        "The Customer balance is insufficient."),
                Arguments.of(
                        LedgerType.WITHDRAWAL_HOLD,
                        "Available balance is insufficient."),
                Arguments.of(
                        LedgerType.PRODUCT_PURCHASE,
                        "Available balance is insufficient."));
    }

    private CustomerBo insertCustomer(String phone, String invitationCode, String balance) {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(952_000L + createdCustomerIds.size());
        customer.setDialCode("234");
        customer.setPhone(phone);
        customer.setPassword("hash");
        customer.setNickname("Movement Customer");
        customer.setStatus(true);
        customer.setInvitationCode(invitationCode);
        customer.setRegIp("127.0.0.1");
        customer.setBalance(new BigDecimal(balance));
        assertThat(customerDao.insert(customer)).isEqualTo(1);
        createdCustomerIds.add(customer.getId());
        return customer;
    }

    private PageResult<AdminLedgerVo> findLedger(CustomerBo customer, String reference) {
        AdminLedgerPageDto query = new AdminLedgerPageDto();
        query.setPageSize(50L);
        query.setDialCode(customer.getDialCode());
        query.setPhone(customer.getPhone());
        query.setRef(reference);
        return customerLedgerQueryService.getAdminPage(query);
    }

    private PageResult<AdminLedgerVo> findLedger(String reference) {
        AdminLedgerPageDto query = new AdminLedgerPageDto();
        query.setPageSize(50L);
        query.setRef(reference);
        return customerLedgerQueryService.getAdminPage(query);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting for concurrent movement");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for concurrent movement", exception);
        }
    }
}
