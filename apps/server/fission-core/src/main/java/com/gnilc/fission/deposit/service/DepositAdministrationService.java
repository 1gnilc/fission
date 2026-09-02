package com.gnilc.fission.deposit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.deposit.dao.DepositDao;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.fission.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.fission.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.AdminDepositVo;
import com.gnilc.fission.deposit.DepositAmountRules;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.IdUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class DepositAdministrationService {
    private final DepositDao depositDao;
    private final DepositRecordService depositRecordService;
    private final PaymentTransactionService paymentTransactionService;
    private final PaymentSubTransactionApplication subTransactions;
    private final UserContextService userContextService;
    private final I18nMessageService i18nMessageService;

    public DepositAdministrationService(
            DepositDao depositDao,
            DepositRecordService depositRecordService,
            PaymentTransactionService paymentTransactionService,
            PaymentSubTransactionApplication subTransactions,
            UserContextService userContextService,
            I18nMessageService i18nMessageService) {
        this.depositDao = depositDao;
        this.depositRecordService = depositRecordService;
        this.paymentTransactionService = paymentTransactionService;
        this.subTransactions = subTransactions;
        this.userContextService = userContextService;
        this.i18nMessageService = i18nMessageService;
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
                i18nMessageService.get("system.deposit.notFound"));
        AdminDepositDetailVo result = depositDao.selectAdminDetail(transactionNo);
        Preconditions.checkCondition(result != null,
                i18nMessageService.get("system.deposit.notFound"));
        return result;
    }

    public void complete(String transactionNo, DepositCompletionDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.completion.required"));
        BigDecimal amount;
        try {
            amount = DepositAmountRules.parseProviderAmount(dto.getAmount());
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get(
                            "system.deposit.completion.amount.invalid"),
                    exception);
        }
        String reason = dto.getReason();
        Preconditions.checkArgument(reason != null
                        && !reason.isEmpty()
                        && reason.codePointCount(0, reason.length()) <= 500
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(
                        reason),
                i18nMessageService.get(
                        "system.deposit.completion.reason.invalid"));
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                transactionNo, false);
        DepositBo deposit = transaction == null
                || transaction.getType() != PaymentTransactionType.DEPOSIT
                ? null
                : depositRecordService.getById(transaction.getRefId(), false);
        Preconditions.checkCondition(deposit != null,
                i18nMessageService.get("system.deposit.notFound"));
        Long adminId = userContextService.getUserId();
        Preconditions.checkError(adminId != null && adminId > 0,
                "Current Admin User is missing");
        PaymentSubTransactionResult result = subTransactions.apply(
                new VerifiedPaymentSubTransaction(
                PaymentOperation.COLLECTION,
                transactionNo,
                PaymentSubTransactionType.INITIAL,
                PaymentSubTransactionOutcome.SUCCEEDED,
                transaction.getProviderTransactionNo(),
                null,
                amount,
                PaymentCompletionSource.ADMIN,
                adminId,
                reason));
        Preconditions.checkCondition(
                result.getStatus() != PaymentSubTransactionStatus.CONFLICT,
                i18nMessageService.get("system.deposit.state.conflict"));
    }

    private void validateQuery(AdminDepositPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                i18nMessageService.get("system.customer.phone.complete.required"));
        validateAmount(dto.getPrincipalMin());
        validateAmount(dto.getPrincipalMax());
        Preconditions.checkArgument(dto.getPrincipalMin() == null
                        || dto.getPrincipalMax() == null
                        || dto.getPrincipalMax().compareTo(dto.getPrincipalMin()) >= 0,
                i18nMessageService.get("system.deposit.principal.range.invalid"));
        validateRange(dto.getCreatedFrom(), dto.getCreatedTo());
        validateRange(dto.getPaidFrom(), dto.getPaidTo());
    }

    private void validateAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount == null
                        || amount.signum() >= 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(amount),
                i18nMessageService.get("system.deposit.principal.range.invalid"));
    }

    private void validateRange(Instant from, Instant to) {
        Preconditions.checkArgument(from == null || to == null || !from.isAfter(to),
                i18nMessageService.get("system.deposit.time.range.invalid"));
    }
}
