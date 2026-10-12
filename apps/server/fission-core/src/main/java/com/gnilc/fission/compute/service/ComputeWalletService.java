package com.gnilc.fission.compute.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.compute.dao.ComputeWalletDao;
import com.gnilc.fission.compute.entity.ComputeWalletEarningTier;
import com.gnilc.fission.compute.entity.bo.ComputeWalletRecordBo;
import com.gnilc.fission.compute.entity.dto.AdminComputeWalletPageDto;
import com.gnilc.fission.compute.entity.dto.ComputeWalletPageDto;
import com.gnilc.fission.compute.entity.dto.ComputeWalletTransferDto;
import com.gnilc.fission.compute.entity.enums.ComputeWalletRecordType;
import com.gnilc.fission.compute.entity.vo.ComputeWalletRecordVo;
import com.gnilc.fission.compute.entity.vo.ComputeWalletVo;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.utils.FinancialAmountRules;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class ComputeWalletService {
    private final ComputeWalletDao walletDao;
    private final CustomerContextService customers;
    private final CustomerService customerService;
    private final CustomerPaymentPasswordService paymentPasswordService;
    private final CustomerBalanceMovementService balanceMovements;
    private final SettingService settings;
    private final ComputeWalletSettingService walletSettings;
    private final I18nMessageService messages;
    private final Clock clock;

    public ComputeWalletService(ComputeWalletDao walletDao, CustomerContextService customers, CustomerService customerService,
            CustomerPaymentPasswordService paymentPasswordService, CustomerBalanceMovementService balanceMovements,
            SettingService settings, ComputeWalletSettingService walletSettings, I18nMessageService messages, Clock clock) {
        this.walletDao = walletDao;
        this.customers = customers;
        this.customerService = customerService;
        this.paymentPasswordService = paymentPasswordService;
        this.balanceMovements = balanceMovements;
        this.settings = settings;
        this.walletSettings = walletSettings;
        this.messages = messages;
        this.clock = clock;
    }

    public ComputeWalletVo summary() {
        CustomerBo customer = customers.requireCurrentCustomer();
        ComputeWalletVo result = new ComputeWalletVo();
        result.setBalance(customer.getComputeWalletBalance());
        result.setEarningTotal(customer.getComputeEarningTotal());
        List<ComputeWalletEarningTier> tiers = walletSettings.getTiers();
        ComputeWalletEarningTier tier = selectTier(tiers, customer.getComputeWalletBalance());
        result.setEarningTiers(tiers);
        result.setDailyEarningRate(tier == null ? "0.00" : tier.getDailyEarningRate());
        result.setCurrentTierMinimumBalance(tier == null ? null : tier.getMinimumBalance());
        result.setTimeZone(settings.get(SettingKeys.WORK_SCHEDULE_TIME_ZONE).getId());
        return result;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void store(ComputeWalletTransferDto dto) {
        transfer(dto, ComputeWalletRecordType.TRANSFER_IN);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void takeOut(ComputeWalletTransferDto dto) {
        transfer(dto, ComputeWalletRecordType.TRANSFER_OUT);
    }

    private void transfer(ComputeWalletTransferDto dto, ComputeWalletRecordType type) {
        Preconditions.checkArgument(dto != null && dto.getAmount() != null
                        && dto.getAmount().signum() > 0
                        && FinancialAmountRules.hasAtMostStorageScale(dto.getAmount())
                        && dto.getAmount().stripTrailingZeros().scale() <= 2,
                messages.get("system.computeWallet.amount.invalid"));
        CustomerBo current = customers.requireCurrentCustomer();
        PasswordVerifyResult password = paymentPasswordService.verifyPaymentPassword(
                current.getId(), dto.getPaymentPassword());
        Preconditions.checkCondition(password != PasswordVerifyResult.LOCKED,
                messages.get("system.customer.paymentPassword.locked"));
        Preconditions.checkArgument(password == PasswordVerifyResult.CORRECT,
                messages.get("system.customer.paymentPassword.current.incorrect"));
        CustomerBo customer = lockCustomer(current.getId());
        BigDecimal amount = dto.getAmount().setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal before = customer.getComputeWalletBalance();
        boolean storing = type == ComputeWalletRecordType.TRANSFER_IN;
        Preconditions.checkCondition(storing || before.compareTo(amount) >= 0,
                messages.get("system.computeWallet.balance.insufficient"));
        BigDecimal after = storing ? before.add(amount) : before.subtract(amount);
        requireAmountFits(after);
        ComputeWalletRecordBo entry = entry(customer, type, amount, before, after);
        insert(entry);
        balanceMovements.apply(customer.getId(), storing ? LedgerType.COMPUTE_WALLET_IN
                : LedgerType.COMPUTE_WALLET_OUT, amount, entry.getId().toString());
        update(customer.getId(), after, customer.getComputeEarningTotal());
    }

    // READ_COMMITTED keeps history reads fresh after waiting for a concurrent transfer's row lock.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void settle(Long customerId) {
        CustomerBo customer = lockCustomer(customerId);
        var zone = settings.get(SettingKeys.WORK_SCHEDULE_TIME_ZONE);
        LocalDate today = clock.instant().atZone(zone).toLocalDate();
        var firstFunding = walletDao.firstFunding(customerId);
        if (firstFunding == null) return;
        LocalDate last = walletDao.lastSettlement(customerId);
        LocalDate date = last == null ? firstFunding.atZone(zone).toLocalDate().plusDays(1) : last.plusDays(1);
        if (date.isAfter(today)) return;
        List<ComputeWalletEarningTier> tiers = walletSettings.getTiers();
        BigDecimal balance = customer.getComputeWalletBalance();
        BigDecimal earned = customer.getComputeEarningTotal();
        while (!date.isAfter(today)) {
            BigDecimal base = walletDao.settlementBalance(customerId, date, date.atStartOfDay(zone).toInstant());
            Preconditions.checkError(base.signum() >= 0, messages.get("system.computeWallet.balance.invalid"));
            ComputeWalletEarningTier tier = selectTier(tiers, base);
            BigDecimal rate = tier == null ? BigDecimal.ZERO : new BigDecimal(tier.getDailyEarningRate());
            BigDecimal amount = base.multiply(rate).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
            BigDecimal after = balance.add(amount);
            earned = earned.add(amount);
            requireAmountFits(after);
            requireAmountFits(earned);
            ComputeWalletRecordBo entry = entry(customer, ComputeWalletRecordType.EARNING, amount, balance, after);
            entry.setSettlementDate(date);
            entry.setSettlementBalance(base);
            entry.setEarningRate(rate);
            // Zero earnings also close the date; the unique key is the final idempotency guard.
            insert(entry);
            balance = after;
            date = date.plusDays(1);
        }
        update(customerId, balance, earned);
    }

    private ComputeWalletEarningTier selectTier(List<ComputeWalletEarningTier> tiers, BigDecimal balance) {
        for (int index = tiers.size() - 1; index >= 0; index--) {
            ComputeWalletEarningTier tier = tiers.get(index);
            if (new BigDecimal(tier.getMinimumBalance()).compareTo(balance) <= 0) return tier;
        }
        return null;
    }

    public PageResult<ComputeWalletRecordVo> customerPage(ComputeWalletPageDto dto) {
        Preconditions.checkArgument(dto != null, messages.get("system.ledger.query.required"));
        Long customerId = customers.requireCurrentCustomer().getId();
        var page = walletDao.selectPage(dto.getPage(), Wrappers.<ComputeWalletRecordBo>lambdaQuery()
                .eq(ComputeWalletRecordBo::getCustomerId, customerId)
                .gt(ComputeWalletRecordBo::getAmount, BigDecimal.ZERO)
                .eq(dto.getType() != null, ComputeWalletRecordBo::getType, dto.getType())
                .orderByDesc(ComputeWalletRecordBo::getId));
        return PageResult.of(page, page.getRecords().stream().map(entry -> {
            ComputeWalletRecordVo result = new ComputeWalletRecordVo();
            BeanUtils.copyProperties(entry, result);
            return result;
        }).toList());
    }

    public PageResult<ComputeWalletRecordVo> adminPage(AdminComputeWalletPageDto dto) {
        Preconditions.checkArgument(dto != null, messages.get("system.ledger.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                messages.get("system.customer.phone.complete.required"));
        Preconditions.checkArgument(dto.getCreatedFrom() == null || dto.getCreatedTo() == null
                        || !dto.getCreatedFrom().isAfter(dto.getCreatedTo()),
                messages.get("system.ledger.time.range.invalid"));
        var page = dto.getPage();
        return PageResult.of(walletDao.adminPage(new Page<>(page.getCurrent(), page.getSize()), dto));
    }

    private CustomerBo lockCustomer(Long id) {
        CustomerBo customer = customerService.getCustomer(id, true);
        Preconditions.checkCondition(customer != null, messages.get("system.customer.notFound"));
        return customer;
    }
    private void requireAmountFits(BigDecimal amount) {
        Preconditions.checkCondition(FinancialAmountRules.hasAtMostStorageScale(amount),
                messages.get("system.customer.balance.limit.exceeded"));
    }
    private ComputeWalletRecordBo entry(CustomerBo customer, ComputeWalletRecordType type,
            BigDecimal amount, BigDecimal before, BigDecimal after) {
        ComputeWalletRecordBo entry = new ComputeWalletRecordBo();
        entry.setCustomerId(customer.getId());
        entry.setType(type);
        entry.setAmount(amount);
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(after);
        entry.setCreateTime(clock.instant());
        return entry;
    }
    private void insert(ComputeWalletRecordBo entry) {
        Preconditions.checkError(walletDao.insert(entry) == 1, messages.get("system.customer.balance.update.failed"));
    }
    private void update(Long id, BigDecimal balance, BigDecimal earned) {
        Preconditions.checkError(walletDao.updateWallet(id, balance, earned) == 1,
                messages.get("system.customer.balance.update.failed"));
    }
}
