package com.gnilc.novum.payment.service;

import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentOperation;
import com.gnilc.novum.payment.strategy.CollectionCallbackContext;
import com.gnilc.novum.payment.strategy.CollectionChannelConfig;
import com.gnilc.novum.payment.strategy.PaymentChannelStrategy;
import com.gnilc.novum.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.novum.payment.strategy.TransferCallbackContext;
import com.gnilc.novum.payment.strategy.TransferChannelConfig;
import com.gnilc.novum.utils.IdUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

@Service
public class ProviderCallbackDispatcher {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            ProviderCallbackDispatcher.class);
    private final PaymentTransactionService transactions;
    private final PaymentChannelStrategyRegistry strategies;

    public ProviderCallbackDispatcher(
            PaymentTransactionService transactions,
            PaymentChannelStrategyRegistry strategies) {
        this.transactions = transactions;
        this.strategies = strategies;
    }

    public void handleCollection(
            String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        dispatch(PaymentOperation.COLLECTION, transactionNo, request, response);
    }

    public void handleTransfer(
            String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        dispatch(PaymentOperation.TRANSFER, transactionNo, request, response);
    }

    private void dispatch(
            PaymentOperation operation,
            String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        if (!IdUtils.isValidTransactionNo(transactionNo)) {
            LOGGER.warn(
                    "Provider callback rejected before routing: operation={}, reason=invalid transaction number",
                    operation);
            write(response, 400);
            return;
        }
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                transactionNo, false);
        if (!isExecutable(transaction, operation)) {
            LOGGER.warn(
                    "Provider callback rejected before routing: operation={}, transactionNo={}, reason=transaction unavailable or endpoint mismatch",
                    operation,
                    transactionNo);
            write(response, 404);
            return;
        }
        try {
            PaymentChannelStrategy strategy = strategies.require(
                    transaction.getProvider());
            if (operation == PaymentOperation.COLLECTION) {
                strategy.handleCollectionCallback(
                        collectionContext(transaction), request, response);
            } else {
                strategy.handleTransferCallback(
                        transferContext(transaction), request, response);
            }
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Provider callback dispatch failed: operation={}, transactionNo={}, exception={}",
                    operation,
                    transactionNo,
                    exception.getClass().getSimpleName());
            write(response, 500);
        }
    }

    private boolean isExecutable(
            PaymentTransactionBo transaction,
            PaymentOperation operation) {
        return transaction != null
                && transaction.getOperation() == operation
                && transaction.getProvider() != null
                && transaction.getProviderChannelCode() != null
                && transaction.getMchId() != null
                && transaction.getEndpoint() != null
                && transaction.getSecret() != null;
    }

    private CollectionCallbackContext collectionContext(
            PaymentTransactionBo transaction) {
        return new CollectionCallbackContext(
                new CollectionChannelConfig(
                        transaction.getMchId(),
                        transaction.getProviderChannelCode(),
                        URI.create(transaction.getEndpoint()),
                        transaction.getSecret()),
                transaction.getTransactionNo(),
                transaction.getAmount(),
                transaction.getInitiatedAt(),
                transaction.getProviderTransactionNo());
    }

    private TransferCallbackContext transferContext(
            PaymentTransactionBo transaction) {
        return new TransferCallbackContext(
                new TransferChannelConfig(
                        transaction.getMchId(),
                        transaction.getProviderChannelCode(),
                        URI.create(transaction.getEndpoint()),
                        transaction.getSecret()),
                transaction.getTransactionNo(),
                transaction.getAmount(),
                transaction.getInitiatedAt(),
                transaction.getProviderTransactionNo());
    }

    private void write(HttpServletResponse response, int status) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status);
        response.setContentType("text/plain");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("failure");
    }
}
