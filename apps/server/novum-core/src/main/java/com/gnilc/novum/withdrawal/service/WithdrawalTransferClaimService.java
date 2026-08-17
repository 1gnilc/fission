package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.payment.entity.bo.PaymentChannelBo;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentOperation;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;
import com.gnilc.novum.payment.service.PaymentChannelService;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.novum.payment.strategy.TransferChannelConfig;
import com.gnilc.novum.payment.strategy.TransferInitiationRequest;
import com.gnilc.novum.payment.strategy.TransferRecipient;
import com.gnilc.novum.utils.IdUtils;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.time.temporal.ChronoUnit;

@Service
public class WithdrawalTransferClaimService {
    private final WithdrawalDao withdrawals;
    private final PaymentChannelService channels;
    private final PaymentTransactionService transactions;
    private final ProviderCallbackUrlFactory callbackUrls;
    private final Clock clock;
    private final I18nMessageService messages;

    public WithdrawalTransferClaimService(
            WithdrawalDao withdrawals,
            PaymentChannelService channels,
            PaymentTransactionService transactions,
            ProviderCallbackUrlFactory callbackUrls,
            Clock clock,
            I18nMessageService messages) {
        this.withdrawals = withdrawals;
        this.channels = channels;
        this.transactions = transactions;
        this.callbackUrls = callbackUrls;
        this.clock = clock;
        this.messages = messages;
    }

    @Transactional
    public WithdrawalTransferClaim claim(Long withdrawalId) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0,
                messages.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawals.selectByIdForUpdate(withdrawalId);
        Preconditions.checkCondition(withdrawal != null
                        && withdrawal.getStatus() == WithdrawalStatus.APPROVED,
                messages.get("system.withdrawal.state.changed"));
        PaymentChannelBo channel = channels.getEnabled(
                withdrawal.getProvider(), withdrawal.getProviderChannelCode());
        Preconditions.checkCondition(channel != null,
                messages.get("system.withdrawal.transfer.channel.unavailable"));

        PaymentTransactionBo transaction = transactions.getByReference(
                PaymentTransactionType.WITHDRAWAL, withdrawalId, true);
        boolean newTransaction = transaction == null;
        if (transaction == null) {
            transaction = buildTransaction(withdrawal, channel);
        }
        requireReusable(transaction, withdrawal);
        TransferInitiationRequest request = request(withdrawal, transaction);
        if (newTransaction) {
            Preconditions.checkError(transactions.save(transaction),
                    messages.get("system.withdrawal.transfer.claim.failed"));
        }
        Preconditions.checkCondition(withdrawals.transitionStatus(
                        withdrawalId,
                        WithdrawalStatus.APPROVED,
                        WithdrawalStatus.TRANSFERRING,
                        null,
                        null,
                        null) == 1,
                messages.get("system.withdrawal.state.changed"));
        withdrawal.setStatus(WithdrawalStatus.TRANSFERRING);
        return new WithdrawalTransferClaim(withdrawal, transaction, request);
    }

    private PaymentTransactionBo buildTransaction(
            WithdrawalBo withdrawal,
            PaymentChannelBo channel) {
        String transactionNo = IdUtils.generateTransactionNo();
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setRefId(withdrawal.getId());
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setTransactionNo(transactionNo);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setAmount(withdrawal.getNetAmount());
        transaction.setInitiatedAt(clock.instant().truncatedTo(ChronoUnit.SECONDS));
        transaction.setCallbackUrl(callbackUrls.create(
                PaymentOperation.TRANSFER, transactionNo).toString());
        transaction.setPaymentChannelId(channel.getId());
        transaction.setChannelTitle(channel.getTitle());
        transaction.setProvider(channel.getProvider());
        transaction.setProviderChannelCode(channel.getProviderChannelCode());
        transaction.setMchId(channel.getMchId());
        transaction.setEndpoint(channel.getTransferEndpoint());
        transaction.setSecret(channel.getTransferSecret());
        return transaction;
    }

    private void requireReusable(
            PaymentTransactionBo transaction,
            WithdrawalBo withdrawal) {
        Preconditions.checkCondition(
                transaction.getType() == PaymentTransactionType.WITHDRAWAL
                        && transaction.getOperation() == PaymentOperation.TRANSFER
                        && transaction.getRefId().equals(withdrawal.getId())
                        && transaction.getStatus()
                        == PaymentTransactionStatus.IN_PROGRESS
                        && transaction.getAmount().compareTo(
                        withdrawal.getNetAmount()) == 0,
                messages.get("system.withdrawal.state.changed"));
    }

    private TransferInitiationRequest request(
            WithdrawalBo withdrawal,
            PaymentTransactionBo transaction) {
        try {
            return new TransferInitiationRequest(
                    new TransferChannelConfig(
                            transaction.getMchId(),
                            transaction.getProviderChannelCode(),
                            URI.create(transaction.getEndpoint()),
                            transaction.getSecret()),
                    transaction.getTransactionNo(),
                    transaction.getAmount(),
                    transaction.getInitiatedAt(),
                    URI.create(transaction.getCallbackUrl()),
                    "Withdrawal " + transaction.getTransactionNo(),
                    new TransferRecipient(
                            withdrawal.getBankCode(),
                            withdrawal.getAccountHolder(),
                            withdrawal.getAccountNumber()));
        } catch (RuntimeException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.withdrawal.transfer.result.invalid"),
                    exception);
        }
    }
}
