package com.gnilc.fission.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.finance.dao.CustomerLedgerDao;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.dto.AdminLedgerPageDto;
import com.gnilc.fission.finance.entity.dto.CustomerLedgerPageDto;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.entity.vo.AdminLedgerVo;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerVo;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/** Customer 与 Admin 的只读 Customer Balance Ledger 查询。 */
@Service
public class CustomerLedgerQueryService {
    private static final Set<LedgerType> EXPENSE_TYPES = Set.of(
            LedgerType.WITHDRAWAL_HOLD, LedgerType.PENALTY, LedgerType.PRODUCT_PURCHASE);

    private final CustomerLedgerService customerLedgerService;
    private final CustomerLedgerDao customerLedgerDao;
    private final CustomerContextService customerContextService;
    private final I18nMessageService i18nMessageService;

    public CustomerLedgerQueryService(
            CustomerLedgerService customerLedgerService,
            CustomerLedgerDao customerLedgerDao,
            CustomerContextService customerContextService,
            I18nMessageService i18nMessageService) {
        this.customerLedgerService = customerLedgerService;
        this.customerLedgerDao = customerLedgerDao;
        this.customerContextService = customerContextService;
        this.i18nMessageService = i18nMessageService;
    }

    public PageResult<CustomerLedgerVo> getCustomerPage(CustomerLedgerPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.ledger.query.required"));
        validateDirectionType(dto.getDirection(), dto.getType());
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<CustomerLedgerBo> page = customerLedgerService.lambdaQuery()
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
                i18nMessageService.get("system.ledger.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                i18nMessageService.get("system.customer.phone.complete.required"));
        validateDirectionType(dto.getDirection(), dto.getType());
        Preconditions.checkArgument(dto.getAmountMin() == null || dto.getAmountMin().signum() >= 0,
                i18nMessageService.get("system.ledger.amount.range.invalid"));
        Preconditions.checkArgument(dto.getAmountMax() == null || dto.getAmountMax().signum() >= 0,
                i18nMessageService.get("system.ledger.amount.range.invalid"));
        Preconditions.checkArgument(dto.getAmountMin() == null
                        || dto.getAmountMax() == null
                        || dto.getAmountMin().compareTo(dto.getAmountMax()) <= 0,
                i18nMessageService.get("system.ledger.amount.range.invalid"));
        Preconditions.checkArgument(dto.getCreatedFrom() == null
                        || dto.getCreatedTo() == null
                        || !dto.getCreatedFrom().isAfter(dto.getCreatedTo()),
                i18nMessageService.get("system.ledger.time.range.invalid"));
        IPage<?> requested = dto.getPage();
        return PageResult.of(customerLedgerDao.selectAdminPage(
                new Page<>(requested.getCurrent(), requested.getSize()), dto));
    }

    private void validateDirectionType(LedgerDirection direction, LedgerType type) {
        if (direction == null || type == null) {
            return;
        }
        LedgerDirection expected = EXPENSE_TYPES.contains(type)
                ? LedgerDirection.EXPENSE : LedgerDirection.INCOME;
        Preconditions.checkArgument(direction == expected,
                i18nMessageService.get("system.ledger.direction.type.invalid"));
    }

    private CustomerLedgerVo toCustomerVo(CustomerLedgerBo entry) {
        CustomerLedgerVo result = new CustomerLedgerVo();
        result.setType(entry.getType());
        result.setDirection(entry.getDirection());
        result.setAmount(entry.getAmount());
        result.setBalanceBefore(entry.getBalanceBefore());
        result.setBalanceAfter(entry.getBalanceAfter());
        result.setCreateTime(entry.getCreateTime());
        return result;
    }
}
