package com.gnilc.fission.finance.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.finance.dao.CustomerLedgerDao;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.utils.FinancialAmountRules;
import org.springframework.stereotype.Service;

/** Customer Balance Ledger 持久化服务实现。 */
@Service
public class CustomerLedgerServiceImpl extends ServiceImpl<CustomerLedgerDao, CustomerLedgerBo>
        implements CustomerLedgerService {
    @Override
    public boolean append(CustomerLedgerBo entry) {
        if (!isValid(entry)) {
            throw new IllegalArgumentException("Invalid Customer Balance Ledger Entry");
        }
        return save(entry);
    }

    private boolean isValid(CustomerLedgerBo entry) {
        if (entry == null || entry.getCustomerId() == null
                || entry.getType() == null || entry.getDirection() == null
                || entry.getAmount() == null || entry.getAmount().signum() <= 0
                || !FinancialAmountRules.hasAtMostStorageScale(entry.getAmount())
                || entry.getBalanceBefore() == null || entry.getBalanceBefore().signum() < 0
                || !FinancialAmountRules.hasAtMostStorageScale(
                entry.getBalanceBefore())
                || entry.getBalanceAfter() == null || entry.getBalanceAfter().signum() < 0
                || !FinancialAmountRules.hasAtMostStorageScale(
                entry.getBalanceAfter())
                || entry.getRef() == null || entry.getRef().isEmpty()) {
            return false;
        }
        LedgerDirection expected = expectedDirection(entry.getType());
        if (entry.getDirection() != expected) {
            return false;
        }
        return expected == LedgerDirection.INCOME
                ? entry.getBalanceBefore().add(entry.getAmount())
                        .compareTo(entry.getBalanceAfter()) == 0
                : entry.getBalanceBefore().subtract(entry.getAmount())
                        .compareTo(entry.getBalanceAfter()) == 0;
    }

    private LedgerDirection expectedDirection(LedgerType type) {
        return switch (type) {
            case WITHDRAWAL_HOLD, PENALTY, PRODUCT_PURCHASE -> LedgerDirection.EXPENSE;
            default -> LedgerDirection.INCOME;
        };
    }
}
