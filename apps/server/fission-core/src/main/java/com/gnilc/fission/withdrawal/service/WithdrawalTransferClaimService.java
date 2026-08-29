package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.payment.strategy.transfer.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import com.gnilc.fission.utils.IdUtils;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.WithdrawalTransferStateRules;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.time.temporal.ChronoUnit;

@Service
public class WithdrawalTransferClaimService {
    private final WithdrawalDao withdrawalDao;
    private final PaymentBankService paymentBankService;
    private final PaymentChannelService paymentChannelService;
    private final PaymentTransactionService paymentTransactionService;
    private final ProviderCallbackUrlFactory callbackUrlFactory;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    public WithdrawalTransferClaimService(
            WithdrawalDao withdrawalDao,
            PaymentBankService paymentBankService,
            PaymentChannelService paymentChannelService,
            PaymentTransactionService paymentTransactionService,
            ProviderCallbackUrlFactory callbackUrlFactory,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.withdrawalDao = withdrawalDao;
        this.paymentBankService = paymentBankService;
        this.paymentChannelService = paymentChannelService;
        this.paymentTransactionService = paymentTransactionService;
        this.callbackUrlFactory = callbackUrlFactory;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional
    public WithdrawalTransferClaim create(
            Long withdrawalId, Long paymentChannelId) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        Preconditions.checkArgument(paymentChannelId != null
                        && paymentChannelId > 0,
                i18nMessageService.get("system.withdrawal.transfer.channel.unavailable"));
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(withdrawalId);
        Preconditions.checkCondition(withdrawal != null
                        && isAttemptCreationStatus(withdrawal.getStatus()),
                i18nMessageService.get("system.withdrawal.state.changed"));
        Preconditions.checkCondition(
                paymentTransactionService.getActiveTransfer(
                        withdrawalId, false) == null,
                i18nMessageService.get("system.withdrawal.transfer.attempt.inconsistent"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));

        PaymentChannelBo channel = paymentChannelService.getEnabled(paymentChannelId);
        Preconditions.checkCondition(channel != null,
                i18nMessageService.get("system.withdrawal.transfer.channel.unavailable"));
        PaymentBankRouting routing = paymentBankService.requireRouting(
                withdrawal.getPaymentBankId());
        Preconditions.checkCondition(routing.supports(channel.getProvider()),
                i18nMessageService.get("system.withdrawal.transfer.channel.unavailable"));
        String providerBankCode = routing.requireProviderBankCode(
                channel.getProvider());
        PaymentTransactionBo transaction = buildTransaction(
                withdrawal, channel, providerBankCode);
        TransferInitiationRequest request = request(withdrawal, transaction);
        Preconditions.checkError(paymentTransactionService.save(transaction),
                i18nMessageService.get("system.withdrawal.transfer.claim.failed"));
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        withdrawalId,
                        withdrawal.getStatus(),
                        WithdrawalStatus.TRANSFER_INITIATING,
                        null,
                        null,
                        null) == 1,
                i18nMessageService.get("system.withdrawal.state.changed"));
        withdrawal.setStatus(WithdrawalStatus.TRANSFER_INITIATING);
        return new WithdrawalTransferClaim(withdrawal, transaction, request);
    }

    @Transactional(readOnly = true)
    public WithdrawalTransferClaim loadForInvocation(Long withdrawalId) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawalDao.selectById(withdrawalId);
        PaymentTransactionBo transaction = paymentTransactionService.getActiveTransfer(
                withdrawalId, false);
        if (withdrawal != null) {
            WithdrawalTransferStateRules.requireValid(
                    withdrawal.getId(),
                    withdrawal.getStatus(),
                    withdrawal.getTerminationReason(),
                    paymentTransactionService.getTransferHistory(withdrawal.getId()));
        }
        Preconditions.checkCondition(withdrawal != null
                        && withdrawal.getStatus()
                        == WithdrawalStatus.TRANSFER_INITIATING
                        && transaction != null
                        && transaction.getStatus()
                        == PaymentTransactionStatus.IN_PROGRESS,
                i18nMessageService.get("system.withdrawal.state.changed"));
        return new WithdrawalTransferClaim(
                withdrawal, transaction, request(withdrawal, transaction));
    }

    private boolean isAttemptCreationStatus(WithdrawalStatus status) {
        return status == WithdrawalStatus.APPROVED
                || status == WithdrawalStatus.TRANSFER_RETRY_PENDING;
    }

    private PaymentTransactionBo buildTransaction(
            WithdrawalBo withdrawal,
            PaymentChannelBo channel,
            String providerBankCode) {
        String transactionNo = IdUtils.generateTransactionNo();
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setRefId(withdrawal.getId());
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setTransactionNo(transactionNo);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setAmount(withdrawal.getNetAmount());
        transaction.setInitiatedAt(clock.instant().truncatedTo(ChronoUnit.SECONDS));
        transaction.setCallbackUrl(callbackUrlFactory.create(
                PaymentOperation.TRANSFER, transactionNo).toString());
        transaction.setPaymentChannelId(channel.getId());
        transaction.setChannelTitle(channel.getTitle());
        transaction.setProvider(channel.getProvider());
        transaction.setProviderChannelCode(channel.getProviderChannelCode());
        transaction.setAppId(channel.getAppId());
        transaction.setProviderBankCode(providerBankCode);
        transaction.setMchId(channel.getMchId());
        transaction.setEndpoint(channel.getTransferEndpoint());
        transaction.setSecret(channel.getTransferSecret());
        return transaction;
    }

    private TransferInitiationRequest request(
            WithdrawalBo withdrawal,
            PaymentTransactionBo transaction) {
        String collectionSecret = null;
        if (transaction.getProvider() == PaymentProvider.SUPPAY) {
            PaymentChannelBo channel = paymentChannelService.getById(
                    transaction.getPaymentChannelId());
            Preconditions.checkCondition(
                    channel != null
                            && channel.getProvider()
                            == PaymentProvider.SUPPAY,
                    i18nMessageService.get(
                            "system.withdrawal.transfer.channel.unavailable"));
            // 按已确认的简化规则不新增 Payment Transaction 密钥快照字段：
            // Suppay 代付请求仍使用交易中的代付密钥，同步响应使用当前所选
            // Payment Channel 的代收密钥；Callback 不走这里。密钥轮换会影响重试。
            collectionSecret = channel.getCollectionSecret();
        }
        try {
            return new TransferInitiationRequest(
                    new TransferChannelConfig(
                            transaction.getMchId(),
                            transaction.getAppId(),
                            transaction.getProviderChannelCode(),
                            URI.create(transaction.getEndpoint()),
                            transaction.getSecret(),
                            collectionSecret),
                    transaction.getTransactionNo(),
                    transaction.getAmount(),
                    transaction.getInitiatedAt(),
                    URI.create(transaction.getCallbackUrl()),
                    "Withdrawal " + transaction.getTransactionNo(),
                    new TransferRecipient(
                            transaction.getProviderBankCode(),
                            withdrawal.getAccountHolder(),
                            withdrawal.getAccountNumber()));
        } catch (RuntimeException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.withdrawal.transfer.result.invalid"), exception);
        }
    }

}
