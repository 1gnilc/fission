package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

@Component
public final class TransferCallbackRouter {
    private final ProviderCallbackRouteResolver providerCallbackRouteResolver;
    private final ProviderCallbackFailureResponder providerCallbackFailureResponder;

    TransferCallbackRouter(
            ProviderCallbackRouteResolver providerCallbackRouteResolver,
            ProviderCallbackFailureResponder providerCallbackFailureResponder) {
        this.providerCallbackRouteResolver = providerCallbackRouteResolver;
        this.providerCallbackFailureResponder = providerCallbackFailureResponder;
    }

    public void handle(
            String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) {
        ProviderCallbackRouteResolver.Resolution resolution = providerCallbackRouteResolver.resolve(
                transactionNo, PaymentOperation.TRANSFER);
        if (resolution.rejected()) {
            providerCallbackFailureResponder.write(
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
