package com.gnilc.novum.payment.callback;

import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentOperation;
import com.gnilc.novum.payment.strategy.TransferCallbackConfig;
import com.gnilc.novum.payment.strategy.TransferCallbackContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

@Component
public final class TransferCallbackRouter {
    private final ProviderCallbackRouteResolver routes;
    private final ProviderCallbackFailureResponder failures;

    TransferCallbackRouter(
            ProviderCallbackRouteResolver routes,
            ProviderCallbackFailureResponder failures) {
        this.routes = routes;
        this.failures = failures;
    }

    public void handle(
            String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) {
        ProviderCallbackRouteResolver.Resolution resolution = routes.resolve(
                transactionNo, PaymentOperation.TRANSFER);
        if (resolution.rejected()) {
            failures.write(
                    PaymentOperation.TRANSFER,
                    transactionNo,
                    resolution.getRejectionStatus(),
                    response);
            return;
        }
        PaymentTransactionBo transaction = resolution.getTransaction();
        resolution.getStrategy().handleTransferCallback(
                new TransferCallbackContext(
                        transaction.getId(),
                        new TransferCallbackConfig(
                                transaction.getMchId(),
                                transaction.getSecret()),
                        transaction.getTransactionNo(),
                        transaction.getAmount(),
                        transaction.getProviderTransactionNo()),
                request,
                response);
    }
}
