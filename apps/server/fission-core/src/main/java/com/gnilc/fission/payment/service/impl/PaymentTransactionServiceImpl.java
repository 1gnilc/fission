package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.PaymentTransactionDataRules;
import com.gnilc.fission.payment.dao.PaymentTransactionDao;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.entity.dto.PaymentTransactionPageDto;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionDataVo;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionVo;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Payment Transaction 持久化服务，同时实现发起请求/响应原文的独立事务审计。
 */
@Service("paymentTransactionService")
public class PaymentTransactionServiceImpl
        extends ServiceImpl<PaymentTransactionDao, PaymentTransactionBo>
        implements PaymentTransactionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            PaymentTransactionServiceImpl.class);

    private final I18nMessageService i18nMessageService;

    public PaymentTransactionServiceImpl(I18nMessageService i18nMessageService) {
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public PaymentTransactionBo getByTransactionNo(
            String transactionNo, boolean lock) {
        if (transactionNo == null) {
            return null;
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getTransactionNo, transactionNo)
                .last(lock, "FOR UPDATE")
                .one();
    }

    @Override
    public PaymentTransactionBo getUniqueCollection(
            Long depositId, boolean lock) {
        List<PaymentTransactionBo> matches = referenceQuery(
                PaymentTransactionType.DEPOSIT, depositId, lock);
        return requireAtMostOne(matches, "Collection", depositId);
    }

    @Override
    public List<PaymentTransactionBo> getCollectionsByDepositIds(
            List<Long> depositIds) {
        if (depositIds == null || depositIds.isEmpty()) {
            return List.of();
        }
        List<PaymentTransactionBo> transactions = lambdaQuery()
                .eq(PaymentTransactionBo::getType,
                        PaymentTransactionType.DEPOSIT)
                .eq(PaymentTransactionBo::getOperation,
                        PaymentOperation.COLLECTION)
                .in(PaymentTransactionBo::getRefId, depositIds)
                .list();
        detectDuplicateReferences(transactions, "Collection");
        return transactions;
    }

    @Override
    public PaymentTransactionBo getActiveTransfer(
            Long withdrawalId, boolean lock) {
        if (withdrawalId == null) {
            return null;
        }
        List<PaymentTransactionBo> matches = lambdaQuery()
                .eq(PaymentTransactionBo::getType,
                        PaymentTransactionType.WITHDRAWAL)
                .eq(PaymentTransactionBo::getOperation,
                        PaymentOperation.TRANSFER)
                .eq(PaymentTransactionBo::getRefId, withdrawalId)
                .eq(PaymentTransactionBo::getStatus,
                        PaymentTransactionStatus.IN_PROGRESS)
                .orderByDesc(PaymentTransactionBo::getId)
                .last(lock, "FOR UPDATE")
                .list();
        return requireAtMostOne(matches, "active Transfer", withdrawalId);
    }

    @Override
    public PaymentTransactionBo getLatestTransfer(
            Long withdrawalId, boolean lock) {
        if (withdrawalId == null) {
            return null;
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType,
                        PaymentTransactionType.WITHDRAWAL)
                .eq(PaymentTransactionBo::getOperation,
                        PaymentOperation.TRANSFER)
                .eq(PaymentTransactionBo::getRefId, withdrawalId)
                .orderByDesc(PaymentTransactionBo::getCreateTime)
                .orderByDesc(PaymentTransactionBo::getId)
                .last((lock ? "LIMIT 1 FOR UPDATE" : "LIMIT 1"))
                .one();
    }

    @Override
    public List<PaymentTransactionBo> getTransferHistory(Long withdrawalId) {
        if (withdrawalId == null) {
            return List.of();
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType,
                        PaymentTransactionType.WITHDRAWAL)
                .eq(PaymentTransactionBo::getOperation,
                        PaymentOperation.TRANSFER)
                .eq(PaymentTransactionBo::getRefId, withdrawalId)
                .orderByDesc(PaymentTransactionBo::getCreateTime)
                .orderByDesc(PaymentTransactionBo::getId)
                .list();
    }

    @Override
    public List<PaymentTransactionBo> getTransfersByWithdrawalIds(
            List<Long> withdrawalIds) {
        if (withdrawalIds == null || withdrawalIds.isEmpty()) {
            return List.of();
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType,
                        PaymentTransactionType.WITHDRAWAL)
                .eq(PaymentTransactionBo::getOperation,
                        PaymentOperation.TRANSFER)
                .in(PaymentTransactionBo::getRefId, withdrawalIds)
                .orderByDesc(PaymentTransactionBo::getCreateTime)
                .orderByDesc(PaymentTransactionBo::getId)
                .list();
    }

    @Override
    public List<PaymentTransactionBo> getStaleInProgressDeposits(
            Instant createdBefore) {
        if (createdBefore == null) {
            return List.of();
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType,
                        PaymentTransactionType.DEPOSIT)
                .eq(PaymentTransactionBo::getStatus,
                        PaymentTransactionStatus.IN_PROGRESS)
                .lt(PaymentTransactionBo::getCreateTime, createdBefore)
                .orderByAsc(PaymentTransactionBo::getId)
                .list();
    }

    @Override
    public PageResult<PaymentTransactionVo> getPage(
            PaymentTransactionPageDto dto) {
        PaymentTransactionPageDto query = dto == null
                ? new PaymentTransactionPageDto() : dto;
        Preconditions.checkArgument(query.getInitiatedFrom() == null
                        || query.getInitiatedTo() == null
                        || !query.getInitiatedFrom().isAfter(
                                query.getInitiatedTo()),
                i18nMessageService.get(
                        "system.payment.transaction.time.range.invalid"));
        IPage<PaymentTransactionVo> page = baseMapper.selectAdminPage(
                query.getPage(), query);
        return PageResult.of(page);
    }

    /**
     * 在 REQUIRES_NEW 事务中保存本次请求，并清空上一次响应，避免重试后误读旧响应。
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordRequest(String transactionNo, String requestData) {
        PaymentTransactionDataRules.requireRequest(requestData);
        PaymentTransactionBo transaction = requireByTransactionNo(transactionNo);
        transaction.setRequestData(requestData);
        transaction.setResponseData(null);
        Preconditions.checkError(updateById(transaction),
                i18nMessageService.get(
                        "system.payment.transaction.data.save.failed"));
    }

    /** 在 REQUIRES_NEW 事务中保存尚未解析和验签的完整响应原文。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordResponse(String transactionNo, String responseData) {
        PaymentTransactionDataRules.requireResponse(responseData);
        PaymentTransactionBo transaction = requireByTransactionNo(transactionNo);
        transaction.setResponseData(responseData);
        Preconditions.checkError(updateById(transaction),
                i18nMessageService.get(
                        "system.payment.transaction.data.save.failed"));
    }

    @Override
    @Transactional
    public PaymentTransactionDataVo getData(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get(
                        "system.payment.transaction.notFound"));
        PaymentTransactionBo transaction = getById(id);
        Preconditions.checkCondition(transaction != null,
                i18nMessageService.get(
                        "system.payment.transaction.notFound"));
        return new PaymentTransactionDataVo(
                transaction.getRequestData(), transaction.getResponseData());
    }

    private List<PaymentTransactionBo> referenceQuery(
            PaymentTransactionType type, Long refId, boolean lock) {
        if (refId == null) {
            return List.of();
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType, type)
                .eq(PaymentTransactionBo::getRefId, refId)
                .last(lock, "FOR UPDATE")
                .list();
    }

    private PaymentTransactionBo requireAtMostOne(
            List<PaymentTransactionBo> matches,
            String expectation,
            Long refId) {
        if (matches.size() > 1) {
            LOGGER.error(
                    "Payment Transaction cardinality defect: expectation={}, refId={}, count={}",
                    expectation,
                    refId,
                    matches.size());
            throw new IllegalStateException(
                    "Payment Transaction data is inconsistent");
        }
        return matches.isEmpty() ? null : matches.get(0);
    }

    private void detectDuplicateReferences(
            List<PaymentTransactionBo> transactions,
            String expectation) {
        long unique = transactions.stream()
                .map(PaymentTransactionBo::getRefId)
                .distinct()
                .count();
        if (unique != transactions.size()) {
            LOGGER.error(
                    "Payment Transaction cardinality defect: expectation={}, count={}, uniqueReferences={}",
                    expectation,
                    transactions.size(),
                    unique);
            throw new IllegalStateException(
                    "Payment Transaction data is inconsistent");
        }
    }

    private PaymentTransactionBo requireByTransactionNo(String transactionNo) {
        Preconditions.checkArgument(transactionNo != null,
                i18nMessageService.get(
                        "system.payment.transaction.notFound"));
        PaymentTransactionBo transaction = getByTransactionNo(
                transactionNo, true);
        Preconditions.checkCondition(transaction != null,
                i18nMessageService.get(
                        "system.payment.transaction.notFound"));
        return transaction;
    }
}
