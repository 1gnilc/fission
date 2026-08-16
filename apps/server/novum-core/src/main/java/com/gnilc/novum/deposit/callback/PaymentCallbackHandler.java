package com.gnilc.novum.deposit.callback;

import com.gnilc.novum.common.ip2.Ip2LocationService;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import com.gnilc.novum.deposit.service.PaymentCallbackLogService;
import com.gnilc.novum.deposit.service.PaymentTransactionService;
import com.gnilc.novum.deposit.strategy.DepositChannelStrategy;
import com.gnilc.novum.utils.IdUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/** Provider callback 的有界读取、Strategy 选择与失败响应适配器。 */
@Service
public class PaymentCallbackHandler {
    private final PaymentTransactionService transactions;
    private final PaymentCallbackLogService callbackLogs;
    private final List<DepositChannelStrategy> strategies;
    private final Ip2LocationService ip2Location;
    private final Clock clock;

    public PaymentCallbackHandler(
            PaymentTransactionService transactions,
            PaymentCallbackLogService callbackLogs,
            List<DepositChannelStrategy> strategies,
            Ip2LocationService ip2Location,
            Clock clock) {
        this.transactions = transactions;
        this.callbackLogs = callbackLogs;
        this.strategies = List.copyOf(strategies);
        this.ip2Location = ip2Location;
        this.clock = clock;
    }

    public void handle(
            String txnId,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        if (!IdUtils.isValidTxnId(txnId)) {
            writeResponse(response, 400, "bad request");
            return;
        }
        PaymentTransactionBo transaction = transactions.getByTxnId(txnId, false);
        if (transaction == null) {
            writeResponse(response, 404, "not found");
            return;
        }

        CallbackWrapper wrapper;
        try {
            wrapper = new CallbackWrapper(request);
        } catch (IOException exception) {
            appendFailure(transaction, "", false,
                    PaymentCallbackResult.ERROR, "BODY_READ_ERROR", 500);
            writeResponse(response, 500, "error");
            return;
        }
        String rawBody = new String(wrapper.getCachedBody(), StandardCharsets.UTF_8);
        if (wrapper.isTruncated()) {
            if (appendFailure(transaction, rawBody, true,
                    PaymentCallbackResult.REJECTED, "BODY_TOO_LARGE", 413)) {
                writeResponse(response, 413, "payload too large");
            } else {
                writeResponse(response, 500, "error");
            }
            return;
        }

        List<DepositChannelStrategy> matches = new ArrayList<>();
        boolean predicateFailed = false;
        for (DepositChannelStrategy strategy : strategies) {
            try {
                if (strategy.supportsCallback(wrapper)) {
                    matches.add(strategy);
                }
            } catch (RuntimeException exception) {
                predicateFailed = true;
            }
        }
        if (predicateFailed) {
            failDispatch(transaction, rawBody, "STRATEGY_PREDICATE_ERROR", response);
            return;
        }
        if (matches.isEmpty()) {
            if (appendFailure(transaction, rawBody, false,
                    PaymentCallbackResult.REJECTED, "NO_STRATEGY", 400)) {
                writeResponse(response, 400, "bad request");
            } else {
                writeResponse(response, 500, "error");
            }
            return;
        }
        if (matches.size() > 1) {
            failDispatch(transaction, rawBody, "MULTIPLE_STRATEGIES", response);
            return;
        }

        try {
            matches.get(0).callback(wrapper, response);
        } catch (RuntimeException exception) {
            appendFailure(transaction, rawBody, false,
                    PaymentCallbackResult.ERROR, "PROCESSING_ERROR", 500);
            writeResponse(response, 500, "error");
        }
    }

    private void failDispatch(
            PaymentTransactionBo transaction,
            String rawBody,
            String message,
            HttpServletResponse response) throws IOException {
        appendFailure(transaction, rawBody, false,
                PaymentCallbackResult.ERROR, message, 500);
        writeResponse(response, 500, "error");
    }

    private boolean appendFailure(
            PaymentTransactionBo transaction,
            String rawBody,
            boolean truncated,
            PaymentCallbackResult result,
            String message,
            int status) {
        PaymentCallbackLogBo log = new PaymentCallbackLogBo();
        log.setCreateTime(clock.instant());
        log.setPaymentTransactionId(transaction.getId());
        log.setTxnId(transaction.getTxnId());
        log.setRawBody(rawBody);
        log.setResult(result);
        log.setMessage(message);
        log.setClientIp(ip2Location.getRequestIp());
        log.setHttpStatus(status);
        log.setTruncated(truncated);
        try {
            return callbackLogs.appendIndependent(log);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private void writeResponse(HttpServletResponse response, int status, String body)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status);
        response.setContentType("text/plain");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }
}
