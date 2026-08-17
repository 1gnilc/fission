package com.gnilc.novum.deposit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.context.UserContextService;
import com.gnilc.novum.deposit.dao.DepositDao;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.novum.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.novum.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.novum.deposit.entity.vo.AdminDepositVo;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.utils.DecimalRules;
import com.gnilc.novum.utils.IdUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class DepositAdministrationService {
    private final DepositDao depositDao;
    private final DepositRecordService deposits;
    private final PaymentTransactionService transactions;
    private final DepositCompletionService completion;
    private final UserContextService userContext;
    private final I18nMessageService messages;

    public DepositAdministrationService(
            DepositDao depositDao,
            DepositRecordService deposits,
            PaymentTransactionService transactions,
            DepositCompletionService completion,
            UserContextService userContext,
            I18nMessageService messages) {
        this.depositDao = depositDao;
        this.deposits = deposits;
        this.transactions = transactions;
        this.completion = completion;
        this.userContext = userContext;
        this.messages = messages;
    }

    public PageResult<AdminDepositVo> getPage(AdminDepositPageDto dto) {
        validateQuery(dto);
        IPage<?> requested = dto.getPage();
        IPage<AdminDepositVo> page = depositDao.selectAdminPage(
                new Page<>(requested.getCurrent(), requested.getSize()), dto);
        return PageResult.of(page);
    }

    public AdminDepositDetailVo getDetail(String transactionNo) {
        Preconditions.checkArgument(IdUtils.isValidTransactionNo(transactionNo),
                messages.get("system.deposit.notFound"));
        AdminDepositDetailVo result = depositDao.selectAdminDetail(transactionNo);
        Preconditions.checkCondition(result != null,
                messages.get("system.deposit.notFound"));
        return result;
    }

    public void complete(String transactionNo, DepositCompletionDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.deposit.completion.required"));
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                transactionNo, false);
        DepositBo deposit = transaction == null
                || transaction.getType() != PaymentTransactionType.DEPOSIT
                ? null
                : deposits.getById(transaction.getRefId(), false);
        Preconditions.checkCondition(deposit != null,
                messages.get("system.deposit.notFound"));
        completion.complete(new DepositCompletionCommand(
                transactionNo,
                deposit.getPrincipal(),
                PaymentCompletionSource.ADMIN,
                userContext.getUserId(),
                dto.getReason()));
    }

    private void validateQuery(AdminDepositPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.deposit.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                messages.get("system.customer.phone.complete.required"));
        validateAmount(dto.getPrincipalMin());
        validateAmount(dto.getPrincipalMax());
        Preconditions.checkArgument(dto.getPrincipalMin() == null
                        || dto.getPrincipalMax() == null
                        || dto.getPrincipalMax().compareTo(dto.getPrincipalMin()) >= 0,
                messages.get("system.deposit.principal.range.invalid"));
    }

    private void validateAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount == null
                        || amount.signum() >= 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(amount),
                messages.get("system.deposit.principal.range.invalid"));
    }
}
