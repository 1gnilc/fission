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
    private final ProviderCallbackRouteResolver providerCallbackRouteResolver;
    private final ProviderCallbackFailureResponder providerCallbackFailureResponder;

    CollectionCallbackRouter(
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
                transactionNo, PaymentOperation.COLLECTION);
        if (resolution.rejected()) {
            providerCallbackFailureResponder.write(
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
                                transaction.getSecret()),
                        transaction.getTransactionNo(),
                        transaction.getAmount(),
                        transaction.getProviderTransactionNo()),
                request,
                response);
    }
}
