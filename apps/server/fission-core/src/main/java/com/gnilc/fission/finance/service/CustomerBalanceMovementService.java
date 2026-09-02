package com.gnilc.fission.finance.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.finance.dao.CustomerBalanceMovementDao;
import com.gnilc.fission.finance.dao.CustomerLedgerDao;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.utils.FinancialAmountRules;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** 原子应用一次 Customer Balance Movement。 */
@Service
public class CustomerBalanceMovementService {
    private static final int LEDGER_REFERENCE_MAX_LENGTH = 64;

    private final CustomerBalanceMovementDao balanceMovementDao;
    private final CustomerLedgerDao customerLedgerDao;
    private final I18nMessageService i18nMessageService;

    public CustomerBalanceMovementService(
            CustomerBalanceMovementDao balanceMovementDao,
            CustomerLedgerDao customerLedgerDao,
            I18nMessageService i18nMessageService) {
        this.balanceMovementDao = balanceMovementDao;
        this.customerLedgerDao = customerLedgerDao;
        this.i18nMessageService = i18nMessageService;
    }

    /** 在所属工作流事务中应用一个 delta，并追加唯一 Ledger Entry。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void apply(Long customerId, LedgerType type, BigDecimal amount, String reference) {
        Preconditions.checkArgument(customerId != null && customerId > 0,
                i18nMessageService.get("system.customer.selection.required"));
        Preconditions.checkArgument(type != null,
                i18nMessageService.get("system.customer.balance.movement.type.required"));
        Preconditions.checkArgument(amount != null
                        && amount.signum() > 0
                        && FinancialAmountRules.hasAtMostStorageScale(amount),
                i18nMessageService.get("system.customer.balance.movement.amount.invalid"));
        Preconditions.checkArgument(reference != null
                        && !reference.isEmpty()
                        && reference.codePointCount(0, reference.length())
                        <= LEDGER_REFERENCE_MAX_LENGTH,
                i18nMessageService.get("system.customer.balance.movement.reference.invalid"));

        try {
            applyMovement(customerId, type, amount, reference);
        } catch (DataAccessException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.customer.balance.update.failed"), exception);
        }
    }

    private void applyMovement(
            Long customerId,
            LedgerType type,
            BigDecimal amount,
            String reference) {
        BigDecimal balanceBefore = balanceMovementDao.selectBalanceForUpdate(customerId);
        Preconditions.checkCondition(balanceBefore != null,
                i18nMessageService.get("system.customer.notFound"));
        Preconditions.checkError(balanceBefore.signum() >= 0
                        && FinancialAmountRules.hasAtMostStorageScale(balanceBefore),
                i18nMessageService.get("system.customer.balance.invalid"));

        BigDecimal normalizedAmount = FinancialAmountRules.normalizeStorage(amount);
        BigDecimal normalizedBefore = FinancialAmountRules.normalizeStorage(balanceBefore);
        LedgerDirection direction = type.direction();
        BigDecimal balanceAfter;
        if (direction == LedgerDirection.INCOME) {
            balanceAfter = normalizedBefore.add(normalizedAmount);
            Preconditions.checkCondition(FinancialAmountRules.hasAtMostStorageScale(balanceAfter),
                    i18nMessageService.get("system.customer.balance.limit.exceeded"));
        } else {
            Preconditions.checkCondition(normalizedBefore.compareTo(normalizedAmount) >= 0,
                    i18nMessageService.get(insufficientBalanceMessage(type)));
            balanceAfter = normalizedBefore.subtract(normalizedAmount);
        }
        balanceAfter = FinancialAmountRules.normalizeStorage(balanceAfter);

        Preconditions.checkError(balanceMovementDao.updateBalance(
                        customerId, normalizedBefore, balanceAfter) == 1,
                i18nMessageService.get("system.customer.balance.update.failed"));

        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customerId);
        entry.setAmount(normalizedAmount);
        entry.setDirection(direction);
        entry.setType(type);
        entry.setRef(reference);
        entry.setBalanceBefore(normalizedBefore);
        entry.setBalanceAfter(balanceAfter);
        Preconditions.checkError(customerLedgerDao.insert(entry) == 1,
                i18nMessageService.get("system.customer.balance.update.failed"));
    }

    private String insufficientBalanceMessage(LedgerType type) {
        return switch (type) {
            case WITHDRAWAL_HOLD -> "system.withdrawal.balance.insufficient";
            case PRODUCT_PURCHASE -> "system.market.order.balance.insufficient";
            default -> "system.customer.balance.insufficient";
        };
    }
}
