package com.gnilc.novum.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.finance.dao.CustomerLedgerDao;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.dto.AdminLedgerPageDto;
import com.gnilc.novum.finance.entity.dto.CustomerLedgerPageDto;
import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.entity.vo.AdminLedgerVo;
import com.gnilc.novum.finance.entity.vo.CustomerLedgerVo;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/** Customer 与 Admin 的只读 Ledger 查询。 */
@Service
public class CustomerLedgerQueryService {
    private static final Set<LedgerType> EXPENSE_TYPES = Set.of(
            LedgerType.WITHDRAWAL_HOLD, LedgerType.PENALTY, LedgerType.PRODUCT_PURCHASE);

    private final CustomerLedgerService ledger;
    private final CustomerLedgerDao ledgerDao;
    private final CustomerContextService customerContext;
    private final I18nMessageService messages;

    public CustomerLedgerQueryService(
            CustomerLedgerService ledger,
            CustomerLedgerDao ledgerDao,
            CustomerContextService customerContext,
            I18nMessageService messages) {
        this.ledger = ledger;
        this.ledgerDao = ledgerDao;
        this.customerContext = customerContext;
        this.messages = messages;
    }

    public PageResult<CustomerLedgerVo> getCustomerPage(CustomerLedgerPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.ledger.query.required"));
        validateDirectionType(dto.getDirection(), dto.getType());
        CustomerBo customer = customerContext.requireCurrentCustomer();
        IPage<CustomerLedgerBo> page = ledger.lambdaQuery()
                .eq(CustomerLedgerBo::getCustomerId, customer.getId())
                .eq(dto.getDirection() != null,
                        CustomerLedgerBo::getDirection, dto.getDirection())
                .eq(dto.getType() != null, CustomerLedgerBo::getType, dto.getType())
                .orderByDesc(CustomerLedgerBo::getCreateTime)
                .orderByDesc(CustomerLedgerBo::getId)
                .page(dto.getPage());
        List<CustomerLedgerVo> rows = page.getRecords().stream()
                .map(this::toCustomerVo)
                .toList();
        return PageResult.of(page, rows);
    }

    public PageResult<AdminLedgerVo> getAdminPage(AdminLedgerPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.ledger.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                messages.get("system.customer.phone.complete.required"));
        validateDirectionType(dto.getDirection(), dto.getType());
        Preconditions.checkArgument(dto.getAmountMin() == null || dto.getAmountMin().signum() >= 0,
                messages.get("system.ledger.amount.range.invalid"));
        Preconditions.checkArgument(dto.getAmountMax() == null || dto.getAmountMax().signum() >= 0,
                messages.get("system.ledger.amount.range.invalid"));
        IPage<?> requested = dto.getPage();
        return PageResult.of(ledgerDao.selectAdminPage(
                new Page<>(requested.getCurrent(), requested.getSize()), dto));
    }

    private void validateDirectionType(LedgerDirection direction, LedgerType type) {
        if (direction == null || type == null) {
            return;
        }
        LedgerDirection expected = EXPENSE_TYPES.contains(type)
                ? LedgerDirection.EXPENSE : LedgerDirection.INCOME;
        Preconditions.checkArgument(direction == expected,
                messages.get("system.ledger.direction.type.invalid"));
    }

    private CustomerLedgerVo toCustomerVo(CustomerLedgerBo entry) {
        CustomerLedgerVo result = new CustomerLedgerVo();
        result.setType(entry.getType());
        result.setDirection(entry.getDirection());
        result.setAmount(entry.getAmount().setScale(2).toPlainString());
        result.setBalanceBefore(entry.getBalanceBefore().setScale(2).toPlainString());
        result.setBalanceAfter(entry.getBalanceAfter().setScale(2).toPlainString());
        result.setCreateTime(entry.getCreateTime());
        return result;
    }
}
