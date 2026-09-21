package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

@Component
public final class CollectionCallbackRouter {
    private final ProviderCallbackRouteResolver routes;
    private final ProviderCallbackFailureResponder failures;

    CollectionCallbackRouter(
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
                transactionNo, PaymentOperation.COLLECTION);
        if (resolution.rejected()) {
            failures.write(
                    PaymentOperation.COLLECTION,
                    transactionNo,
                    resolution.getRejectionStatus(),
                    response);
            return;
        }
        PaymentTransactionBo transaction = resolution.getTransaction();
        resolution.getStrategy().handleCollectionCallback(
                new CollectionCallbackContext(
                        transaction.getId(),
                        new CollectionCallbackConfig(
                                transaction.getMchId(),
                                transaction.getProviderChannelCode(),
                                transaction.getSecret()),
                        transaction.getTransactionNo(),
                        transaction.getAmount(),
                        transaction.getProviderTransactionNo()),
                request,
                response);
    }
}
