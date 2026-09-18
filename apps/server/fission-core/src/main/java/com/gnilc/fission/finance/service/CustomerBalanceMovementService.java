package com.gnilc.fission.finance.service;

import com.gnilc.common.utils.DecimalUtils;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.finance.dao.CustomerBalanceMovementDao;
import com.gnilc.fission.finance.dao.CustomerLedgerDao;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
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
    private final I18nMessageService messages;

    public CustomerBalanceMovementService(
            CustomerBalanceMovementDao balanceMovementDao,
            CustomerLedgerDao customerLedgerDao,
            I18nMessageService messages) {
        this.balanceMovementDao = balanceMovementDao;
        this.customerLedgerDao = customerLedgerDao;
        this.messages = messages;
    }

    /**
     * 在调用方已有事务中应用一次正数金额变动，并同时保存余额快照与流水。
     * <p>金额方向由业务类型决定；本方法不按业务引用去重，调用方必须先完成工作流幂等判断。
     * 存储失败保留原因并转换为既有资金更新错误，整个所属事务回滚。</p>
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void apply(Long customerId, LedgerType type, BigDecimal amount, String reference) {
        Preconditions.checkArgument(customerId != null && customerId > 0,
                messages.get("system.customer.selection.required"));
        Preconditions.checkArgument(type != null,
                messages.get("system.customer.balance.movement.type.required"));
        Preconditions.checkArgument(amount != null
                        && amount.signum() > 0
                        && (DecimalUtils.hasAtMostDecimalPlaces(amount) && amount.precision() - amount.scale() <= 17),
                messages.get("system.customer.balance.movement.amount.invalid"));
        Preconditions.checkArgument(reference != null
                        && !reference.isEmpty()
                        && reference.codePointCount(0, reference.length())
                        <= LEDGER_REFERENCE_MAX_LENGTH,
                messages.get("system.customer.balance.movement.reference.invalid"));

        try {
            applyMovement(customerId, type, amount, reference);
        } catch (DataAccessException exception) {
            throw new UnknownErrorException(
                    messages.get("system.customer.balance.update.failed"), exception);
        }
    }

    private void applyMovement(
            Long customerId,
            LedgerType type,
            BigDecimal amount,
            String reference) {
        // 按客户锁定权威余额；后续余额更新和流水必须共用此事务，才能形成连续的前后余额链。
        BigDecimal balanceBefore = balanceMovementDao.selectBalanceForUpdate(customerId);
        Preconditions.checkCondition(balanceBefore != null,
                messages.get("system.customer.notFound"));
        Preconditions.checkError(balanceBefore.signum() >= 0
                        && (DecimalUtils.hasAtMostDecimalPlaces(balanceBefore) && balanceBefore.precision() - balanceBefore.scale() <= 17),
                messages.get("system.customer.balance.invalid"));

        LedgerDirection direction = type.direction();
        BigDecimal balanceAfter;
        if (direction == LedgerDirection.INCOME) {
            balanceAfter = balanceBefore.add(amount);
            Preconditions.checkCondition((DecimalUtils.hasAtMostDecimalPlaces(balanceAfter) && balanceAfter.precision() - balanceAfter.scale() <= 17),
                    messages.get("system.customer.balance.limit.exceeded"));
        } else {
            Preconditions.checkCondition(balanceBefore.compareTo(amount) >= 0,
                    messages.get(insufficientBalanceMessage(type)));
            balanceAfter = balanceBefore.subtract(amount);
        }

        Preconditions.checkError(balanceMovementDao.updateBalance(
                        customerId, balanceBefore, balanceAfter) == 1,
                messages.get("system.customer.balance.update.failed"));

        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customerId);
        entry.setAmount(amount);
        entry.setDirection(direction);
        entry.setType(type);
        entry.setRef(reference);
        entry.setBalanceBefore(balanceBefore);
        entry.setBalanceAfter(balanceAfter);
        Preconditions.checkError(customerLedgerDao.insert(entry) == 1,
                messages.get("system.customer.balance.update.failed"));
    }

    private String insufficientBalanceMessage(LedgerType type) {
        return switch (type) {
            case WITHDRAWAL_HOLD -> "system.withdrawal.balance.insufficient";
            case PRODUCT_PURCHASE -> "system.market.order.balance.insufficient";
            default -> "system.customer.balance.insufficient";
        };
    }
}
