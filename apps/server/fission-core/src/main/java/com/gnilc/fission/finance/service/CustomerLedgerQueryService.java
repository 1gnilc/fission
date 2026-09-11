package com.gnilc.fission.finance.service;

import com.gnilc.common.utils.DecimalUtils;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.finance.dao.CustomerLedgerDao;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.dto.CustomerLedgerQueryDto;
import com.gnilc.fission.finance.entity.dto.CustomerLedgerSummaryQueryDto;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerVo;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerSummaryVo;
import org.springframework.stereotype.Service;

import java.util.List;

/** Customer Balance Ledger 查询。 */
@Service
public class CustomerLedgerQueryService {
    private final CustomerLedgerDao customerLedgerDao;
    private final CustomerContextService customerContextService;
    private final I18nMessageService i18nMessageService;

    public CustomerLedgerQueryService(
            CustomerLedgerDao customerLedgerDao,
            CustomerContextService customerContextService,
            I18nMessageService i18nMessageService) {
        this.customerLedgerDao = customerLedgerDao;
        this.customerContextService = customerContextService;
        this.i18nMessageService = i18nMessageService;
    }

    public PageResult<CustomerLedgerSummaryVo> getSummaryPage(CustomerLedgerSummaryQueryDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.ledger.query.required"));
        validateDirectionType(dto.getDirection(), dto.getType());
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        // Direct read access avoids reviving the generic IService writer removed from this seam.
        IPage<CustomerLedgerBo> page = customerLedgerDao.selectPage(
                dto.getPage(),
                Wrappers.<CustomerLedgerBo>lambdaQuery()
                .eq(CustomerLedgerBo::getCustomerId, customer.getId())
                .eq(dto.getDirection() != null,
                        CustomerLedgerBo::getDirection, dto.getDirection())
                .eq(dto.getType() != null, CustomerLedgerBo::getType, dto.getType())
                .orderByDesc(CustomerLedgerBo::getCreateTime)
                .orderByDesc(CustomerLedgerBo::getId));
        List<CustomerLedgerSummaryVo> rows = page.getRecords().stream()
                .map(this::toSummaryVo)
                .toList();
        return PageResult.of(page, rows);
    }

    public PageResult<CustomerLedgerVo> getPage(CustomerLedgerQueryDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.ledger.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                i18nMessageService.get("system.customer.phone.complete.required"));
        validateDirectionType(dto.getDirection(), dto.getType());
        Preconditions.checkArgument(dto.getAmountMin() == null || (dto.getAmountMin().signum() >= 0 && DecimalUtils.hasAtMostDecimalPlaces(dto.getAmountMin())),
                i18nMessageService.get("system.ledger.amount.range.invalid"));
        Preconditions.checkArgument(dto.getAmountMax() == null || (dto.getAmountMax().signum() >= 0 && DecimalUtils.hasAtMostDecimalPlaces(dto.getAmountMax())),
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
        return PageResult.of(customerLedgerDao.selectLedgerPage(
                new Page<>(requested.getCurrent(), requested.getSize()), dto));
    }

    private void validateDirectionType(LedgerDirection direction, LedgerType type) {
        if (direction == null || type == null) {
            return;
        }
        LedgerDirection expected = type.direction();
        Preconditions.checkArgument(direction == expected,
                i18nMessageService.get("system.ledger.direction.type.invalid"));
    }

    private CustomerLedgerSummaryVo toSummaryVo(CustomerLedgerBo entry) {
        CustomerLedgerSummaryVo result = new CustomerLedgerSummaryVo();
        result.setType(entry.getType());
        result.setDirection(entry.getDirection());
        result.setAmount(entry.getAmount());
        result.setBalanceBefore(entry.getBalanceBefore());
        result.setBalanceAfter(entry.getBalanceAfter());
        result.setCreateTime(entry.getCreateTime());
        return result;
    }
}
