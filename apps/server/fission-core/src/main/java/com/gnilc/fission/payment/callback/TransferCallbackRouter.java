package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

/** 以本地支付交易快照路由代付回调，将协议响应交由匹配的 Provider 实现拥有。 */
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

    /**
     * 先解析交易快照；无法路由时只写通用失败响应。
     * <p>成功委派后不再次捕获并改写策略响应，避免同一回调被两个出口重复确认。</p>
     */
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
