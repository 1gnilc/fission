package com.gnilc.fission.payment.strategy;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import org.slf4j.LoggerFactory;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 发起和查询方法仅在得到可信结果时返回；已识别的非成功结果通过受检异常表达。
 *
 * <p>
 * Callback 方法接管响应后自行完成日志和 ACK，不向 Controller 抛出普通处理异常。</p>
 */
public interface PaymentChannelStrategy {
    /** 返回该实现唯一对应的 Provider。 */
    PaymentProvider provider();

    /** 发起代收；正常返回即表示已取得可用的收银台信息。 */
    CollectionInitiationResult initiateCollection(
            CollectionInitiationRequest request)
            throws PaymentInitiationException;

    /** 发起代付；正常返回即表示 Provider 已可信受理本次请求。 */
    TransferInitiationResult initiateTransfer(
            TransferInitiationRequest request)
            throws PaymentInitiationException;

    /**
     * 查询代收订单。未提供该能力的通道继承默认实现，并在任何外呼前明确失败。
     */
    default CollectionOrderQueryResult queryCollectionOrder(
            CollectionOrderQueryRequest request)
            throws PaymentQueryException {
        LoggerFactory.getLogger(PaymentChannelStrategy.class).info(
                "event=payment.query.stopped provider={} queryType=COLLECTION_ORDER transactionNo={} "
                        + "queryResult=UNSUPPORTED",
                provider(), PaymentErrorSanitizer.transactionNo(request == null ? null : request.getTransactionNo()));
        throw new UnsupportedPaymentQueryException();
    }

    /** 查询代付订单，只返回通过对应 Provider 协议校验和订单绑定校验的结果。 */
    TransferOrderQueryResult queryTransferOrder(
            TransferOrderQueryRequest request)
            throws PaymentQueryException;

    /** 查询 Mch 余额，只返回通过对应 Provider 协议校验和 Mch 绑定校验的结果。 */
    MchBalanceQueryResult queryMchBalance(
            MchBalanceQueryRequest request)
            throws PaymentQueryException;

    /** 处理代收 Callback，并最多写入一条日志、尝试一次 ACK。 */
    void handleCollectionCallback(
            CollectionCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response);

    /** 处理代付 Callback，并最多写入一条日志、尝试一次 ACK。 */
    void handleTransferCallback(
            TransferCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response);
}
