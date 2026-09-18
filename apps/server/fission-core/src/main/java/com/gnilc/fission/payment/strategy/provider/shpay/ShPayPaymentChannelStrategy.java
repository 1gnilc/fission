package com.gnilc.fission.payment.strategy.provider.shpay;

import com.gnilc.common.utils.DecimalUtils;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.PaymentTransactionDataRules;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.callback.InvalidPaymentCallbackException;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackRequestSnapshot;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** SHPay JSON 协议实现，区分有签名回调、发起响应和辅助查询的验证方式。 */
@Component
public final class ShPayPaymentChannelStrategy implements PaymentChannelStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(ShPayPaymentChannelStrategy.class);
    private static final String COUNTRY_CODE = "NG";
    private static final String CURRENCY = "NGN";
    private static final String COLLECTION_EMAIL = "quality888@gmail.com";
    private static final String SIGN_TYPE = "MD5";
    private static final List<String> CALLBACK_SIGNED_FIELD_NAMES = List.of(
            "event",
            "outTradeNo",
            "transNo",
            "transStatus",
            "transAmt",
            "completionTime");
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(ZoneOffset.UTC);

    private final ProviderInitiationExchange initiationExchange;
    private final PaymentProviderHttpClient httpClient;
    private final PaymentOrderQueryRateLimiter orderQueryRateLimiter;
    private final ShPaySigner signer;
    private final ObjectMapper objectMapper;
    private final PaymentSubTransactionApplication subTransactions;
    private final ProviderCallbackExecutor callbackExecutor;
    private final Clock clock;

    public ShPayPaymentChannelStrategy(
            ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient,
            PaymentOrderQueryRateLimiter orderQueryRateLimiter,
            ShPaySigner signer,
            ObjectMapper objectMapper,
            PaymentSubTransactionApplication subTransactions,
            ProviderCallbackExecutor callbackExecutor,
            Clock clock) {
        this.initiationExchange = initiationExchange;
        this.httpClient = httpClient;
        this.orderQueryRateLimiter = orderQueryRateLimiter;
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.subTransactions = subTransactions;
        this.callbackExecutor = callbackExecutor;
        this.clock = clock;
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.SHPAY;
    }

    @Override
    public CollectionInitiationResult initiateCollection(
            CollectionInitiationRequest request)
            throws PaymentInitiationException {
        String transactionNo = PaymentErrorSanitizer.transactionNo(
                request == null ? null : request.getTransactionNo());
        long started = System.nanoTime();
        String phase = "REQUEST_BUILD";
        LOGGER.info("event=payment.initiation.started provider={} operation=COLLECTION transactionNo={}",
                provider(), transactionNo);
        LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION transactionNo={} phase={}",
                provider(), transactionNo, phase);
        try {
            if (request == null) {
                throw new PaymentInitiationNotSentException(
                        "SHPAY_COLLECTION_REQUEST_INVALID",
                        new ShPayProtocolException(
                                "SHPay Collection request is missing"));
            }
            if (request.getConfig() == null) {
                throw new PaymentInitiationNotSentException(
                        "SHPAY_COLLECTION_REQUEST_INVALID",
                        new ShPayProtocolException(
                                "SHPay Collection config is missing"));
            }
            String body;
            try {
                requireProviderEndpoint(request.getConfig().getEndpoint());
                LinkedHashMap<String, String> fields = commonInitiationFields(
                        request.getConfig().getMchId(),
                        request.getConfig().getAppId(),
                        request.getTransactionNo(),
                        request.getCallbackUrl(),
                        request.getAmount(),
                        request.getDescription());
                fields.put("countryCode", COUNTRY_CODE);
                fields.put("email", COLLECTION_EMAIL);
                phase = "REQUEST_SIGN";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                body = initiationBody(
                        fields, request.getConfig().getSecret());
                PaymentTransactionDataRules.requireRequest(body);
            } catch (ShPayProtocolException | IllegalArgumentException exception) {
                throw new PaymentInitiationNotSentException(
                        "SHPAY_COLLECTION_REQUEST_INVALID", exception);
            }
            phase = "PROVIDER_EXCHANGE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                    + "transactionNo={} phase={}",
                    provider(), transactionNo, phase);
            ProviderHttpResponse response = initiationExchange.executeJson(
                    provider(), PaymentOperation.COLLECTION, request.getTransactionNo(),
                    request.getConfig().getEndpoint(),
                    body);
            try {
                phase = "RESPONSE_PARSE";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                JsonNode result = successfulInitiationResult(response, transactionNo, PaymentOperation.COLLECTION);
                phase = "RESPONSE_BIND";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                requireText(result, "outTradeNo", request.getTransactionNo());
                phase = "RESULT_MAP";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                var initiated = new CollectionInitiationResult(
                        secureUri(requiredText(result, "link")),
                        requiredText(result, "transNo"));
                LOGGER.info("event=payment.initiation.completed provider={} operation=COLLECTION "
                        + "transactionNo={} outcome=ACCEPTED elapsedMs={}",
                        provider(), transactionNo, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                return initiated;
            } catch (PaymentInitiationException exception) {
                throw exception;
            } catch (ShPayProtocolException exception) {
                throw new PaymentInitiationUncertainException(
                        "SHPAY_COLLECTION_RESPONSE_INVALID", exception);
            }

        } catch (PaymentInitiationException exception) {
            String outcome = exception instanceof PaymentInitiationRejectedException ? "REJECTED"
                    : exception instanceof PaymentInitiationNotSentException ? "NOT_SENT" : "UNCERTAIN";
            LOGGER.warn("event=payment.initiation.failed provider={} operation=COLLECTION transactionNo={} "
                    + "phase={} outcome={} code={} providerReason={} elapsedMs={} stack={}",
                    provider(), transactionNo, phase, outcome, PaymentErrorSanitizer.reason(exception),
                    exception instanceof PaymentInitiationRejectedException rejected
                            ? rejected.getSanitizedProviderReason() : "none",
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.failed provider={} operation=COLLECTION transactionNo={} "
                    + "phase={} outcome=ERROR reason={} elapsedMs={} stack={}",
                    provider(), transactionNo, phase, PaymentErrorSanitizer.reason(exception),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    @Override
    public TransferInitiationResult initiateTransfer(
            TransferInitiationRequest request)
            throws PaymentInitiationException {
        String transactionNo = PaymentErrorSanitizer.transactionNo(
                request == null ? null : request.getTransactionNo());
        long started = System.nanoTime();
        String phase = "REQUEST_BUILD";
        LOGGER.info("event=payment.initiation.started provider={} operation=TRANSFER transactionNo={}",
                provider(), transactionNo);
        LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER transactionNo={} phase={}",
                provider(), transactionNo, phase);
        try {
            if (request == null) {
                throw new PaymentInitiationNotSentException(
                        "SHPAY_TRANSFER_REQUEST_INVALID",
                        new ShPayProtocolException(
                                "SHPay Transfer request is missing"));
            }
            String body;
            try {
                requireProviderEndpoint(request.getConfig().getEndpoint());
                if (!(request.getAmount() != null && request.getAmount().signum() > 0 && DecimalUtils.hasAtMostDecimalPlaces(request.getAmount(), 0))) {
                    throw new ShPayProtocolException("TRANSFER_AMOUNT_NOT_INTEGER");
                }
                LinkedHashMap<String, String> fields = commonInitiationFields(
                        request.getConfig().getMchId(),
                        request.getConfig().getAppId(),
                        request.getTransactionNo(),
                        request.getCallbackUrl(),
                        request.getAmount(),
                        request.getDescription());
                fields.put("countryCode", COUNTRY_CODE);
                fields.put("accountName", request.getRecipient().getAccountHolder());
                fields.put("accountNo", request.getRecipient().getAccountNumber());
                fields.put("bankCode", request.getRecipient().getProviderBankCode());
                phase = "REQUEST_SIGN";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                body = initiationBody(
                        fields, request.getConfig().getSecret());
                PaymentTransactionDataRules.requireRequest(body);
            } catch (ShPayProtocolException | IllegalArgumentException exception) {
                throw new PaymentInitiationNotSentException(
                        "SHPAY_TRANSFER_REQUEST_INVALID", exception);
            }
            phase = "PROVIDER_EXCHANGE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                    + "transactionNo={} phase={}",
                    provider(), transactionNo, phase);
            ProviderHttpResponse response = initiationExchange.executeJson(
                    provider(), PaymentOperation.TRANSFER, request.getTransactionNo(),
                    request.getConfig().getEndpoint(),
                    body);
            try {
                phase = "RESPONSE_PARSE";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                JsonNode result = successfulInitiationResult(response, transactionNo, PaymentOperation.TRANSFER);
                phase = "RESPONSE_BIND";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                requireText(result, "outTradeNo", request.getTransactionNo());
                phase = "RESULT_MAP";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                var initiated = new TransferInitiationResult(requiredText(result, "transNo"));
                LOGGER.info("event=payment.initiation.completed provider={} operation=TRANSFER "
                        + "transactionNo={} outcome=ACCEPTED elapsedMs={}",
                        provider(), transactionNo, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                return initiated;
            } catch (PaymentInitiationException exception) {
                throw exception;
            } catch (ShPayProtocolException exception) {
                throw new PaymentInitiationUncertainException(
                        "SHPAY_TRANSFER_RESPONSE_INVALID", exception);
            }

        } catch (PaymentInitiationException exception) {
            String outcome = exception instanceof PaymentInitiationRejectedException ? "REJECTED"
                    : exception instanceof PaymentInitiationNotSentException ? "NOT_SENT" : "UNCERTAIN";
            LOGGER.warn("event=payment.initiation.failed provider={} operation=TRANSFER transactionNo={} "
                    + "phase={} outcome={} code={} providerReason={} elapsedMs={} stack={}",
                    provider(), transactionNo, phase, outcome, PaymentErrorSanitizer.reason(exception),
                    exception instanceof PaymentInitiationRejectedException rejected
                            ? rejected.getSanitizedProviderReason() : "none",
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.failed provider={} operation=TRANSFER transactionNo={} "
                    + "phase={} outcome=ERROR reason={} elapsedMs={} stack={}",
                    provider(), transactionNo, phase, PaymentErrorSanitizer.reason(exception),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    @Override
    public CollectionOrderQueryResult queryCollectionOrder(
            CollectionOrderQueryRequest request) throws PaymentQueryException {
        String reference = PaymentErrorSanitizer.transactionNo(request == null ? null : request.getTransactionNo());
        long started = System.nanoTime();
        String phase = "REQUEST_VALIDATE";
        LOGGER.info("event=payment.query.started provider={} queryType=COLLECTION_ORDER transactionNo={}", provider(), reference);
        try {
            if (request == null) {
                throw new ShPayProtocolException(
                        "SHPay Collection Order Query request is missing");
            }
            phase = "PROVIDER_QUERY";
            JsonNode result = queryOrder(
                    "COLLECTION_ORDER", request.getConfig(),
                    request.getTransactionNo(),
                    request.getProviderTransactionNo());
            phase = "RESULT_MAPPING";
            LOGGER.debug("event=payment.query.step provider={} queryType=COLLECTION_ORDER transactionNo={} phase={}",
                    provider(), reference, phase);
            CollectionOrderStatus status = switch (requiredText(
                    result, "transStatus")) {
                case "SUCCESS" -> CollectionOrderStatus.SUCCEEDED;
                case "PROCESSING" -> CollectionOrderStatus.UNPAID;
                case "FAIL", "REFUNDED" -> CollectionOrderStatus.FAILED;
                default -> throw new ShPayProtocolException(
                        "QUERY_STATUS_INVALID");
            };
            BigDecimal paidAmount = decimal(result, "transAmt", 4);
            var queryResult = new CollectionOrderQueryResult(
                    status,
                    requiredText(result, "transNo"),
                    request.getAmount(),
                    paidAmount);
            LOGGER.info("event=payment.query.completed provider={} queryType=COLLECTION_ORDER transactionNo={} "
                    + "queryResult=SUCCEEDED paymentStatus={} elapsedMs={}",
                    provider(), reference, status, (System.nanoTime() - started) / 1_000_000);
            return queryResult;
        } catch (ShPayProtocolException exception) {
            logQueryFailure("COLLECTION_ORDER", reference, null, phase, started, exception);
            throw queryFailure("COLLECTION_QUERY_FAILED", exception);
        } catch (PaymentQueryException exception) {
            logQueryFailure("COLLECTION_ORDER", reference, null, phase, started, exception);
            throw exception;
        } catch (RuntimeException exception) {
            logQueryFailure("COLLECTION_ORDER", reference, null, phase, started, exception);
            throw exception;
        }
    }

    @Override
    public TransferOrderQueryResult queryTransferOrder(
            TransferOrderQueryRequest request) throws PaymentQueryException {
        String reference = PaymentErrorSanitizer.transactionNo(request == null ? null : request.getTransactionNo());
        long started = System.nanoTime();
        String phase = "REQUEST_VALIDATE";
        LOGGER.info("event=payment.query.started provider={} queryType=TRANSFER_ORDER transactionNo={}", provider(), reference);
        try {
            if (request == null) {
                throw new ShPayProtocolException(
                        "SHPay Transfer Order Query request is missing");
            }
            if (request.getAmount() == null) {
                throw new ShPayProtocolException(
                        "SHPay Transfer Order Query expected Amount is missing");
            }
            phase = "PROVIDER_QUERY";
            JsonNode result = queryOrder(
                    "TRANSFER_ORDER", request.getConfig(),
                    request.getTransactionNo(),
                    request.getProviderTransactionNo());
            phase = "RESULT_MAPPING";
            LOGGER.debug("event=payment.query.step provider={} queryType=TRANSFER_ORDER transactionNo={} phase={}",
                    provider(), reference, phase);
            TransferOrderStatus status = switch (requiredText(
                    result, "transStatus")) {
                case "SUCCESS" -> TransferOrderStatus.SUCCEEDED;
                case "PROCESSING" -> TransferOrderStatus.PROCESSING;
                case "FAIL" -> TransferOrderStatus.FAILED;
                default -> throw new ShPayProtocolException(
                        "QUERY_STATUS_INVALID");
            };
            BigDecimal amount = decimal(result, "transAmt", 6);
            if (!(amount != null && amount.signum() > 0 && DecimalUtils.hasAtMostDecimalPlaces(amount, 0))) {
                throw new ShPayProtocolException(
                        "TRANSFER_QUERY_AMOUNT_NOT_INTEGER");
            }
            if (amount.compareTo(request.getAmount()) != 0) {
                throw new ShPayProtocolException(
                        "SHPay Transfer Order Query Provider Amount does not match expected Amount");
            }
            var queryResult = new TransferOrderQueryResult(
                    status, requiredText(result, "transNo"), amount);
            LOGGER.info("event=payment.query.completed provider={} queryType=TRANSFER_ORDER transactionNo={} "
                    + "queryResult=SUCCEEDED paymentStatus={} elapsedMs={}",
                    provider(), reference, status, (System.nanoTime() - started) / 1_000_000);
            return queryResult;
        } catch (ShPayProtocolException exception) {
            logQueryFailure("TRANSFER_ORDER", reference, null, phase, started, exception);
            throw queryFailure("TRANSFER_QUERY_FAILED", exception);
        } catch (PaymentQueryException exception) {
            logQueryFailure("TRANSFER_ORDER", reference, null, phase, started, exception);
            throw exception;
        } catch (RuntimeException exception) {
            logQueryFailure("TRANSFER_ORDER", reference, null, phase, started, exception);
            throw exception;
        }
    }

    @Override
    public MchBalanceQueryResult queryMchBalance(
            MchBalanceQueryRequest request) throws PaymentQueryException {
        Long channelId = request == null ? null : request.getPaymentChannelId();
        long started = System.nanoTime();
        String phase = "REQUEST_BUILD";
        LOGGER.info("event=payment.query.started provider={} queryType=MCH_BALANCE paymentChannelId={}", provider(), channelId);
        try {
            PaymentQueryConfig config = requireQueryConfig(request);
            LinkedHashMap<String, String> fields = queryIdentityFields(config);
            phase = "REQUEST_SIGN";
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            fields.put("sign", signer.sign(fields, config.getSecret()));
            phase = "REQUEST_ENCODE";
            URI endpoint = queryUri(config.getEndpoint(), fields);
            phase = "HTTP_EXCHANGE";
            ProviderHttpResponse response = executeQueryHttp(endpoint, "MCH_BALANCE", "notApplicable", channelId);
            phase = "RESPONSE_PROCESS";
            JsonNode result = successfulResult(response, "MCH_BALANCE", "notApplicable", channelId);
            phase = "RESPONSE_BIND";
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            requireText(result, "appId", config.getAppId());
            requireText(result, "currency", CURRENCY);
            phase = "RESULT_MAPPING";
            var queryResult = new MchBalanceQueryResult(null, null, decimal(result, "availableAmt", 6));
            LOGGER.info("event=payment.query.completed provider={} queryType=MCH_BALANCE paymentChannelId={} "
                    + "queryResult=SUCCEEDED elapsedMs={}",
                    provider(), channelId, (System.nanoTime() - started) / 1_000_000);
            return queryResult;
        } catch (PaymentQueryException exception) {
            logQueryFailure("MCH_BALANCE", "notApplicable", channelId, phase, started, exception);
            throw exception;
        } catch (PaymentProviderTransportException | ShPayProtocolException exception) {
            logQueryFailure("MCH_BALANCE", "notApplicable", channelId, phase, started, exception);
            throw queryFailure("BALANCE_QUERY_FAILED", exception);
        } catch (RuntimeException exception) {
            logQueryFailure("MCH_BALANCE", "notApplicable", channelId, phase, started, exception);
            throw exception;
        }
    }

    @Override
    public void handleCollectionCallback(
            CollectionCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) {
        callbackExecutor.executePlanned(
                provider(),
                PaymentOperation.COLLECTION,
                context == null ? null : context.getPaymentTransactionId(),
                context == null ? null : context.getTransactionNo(),
                request,
                response,
                snapshot -> collectionCompletion(
                        context, request, snapshot),
                this::acknowledgement);
    }

    @Override
    public void handleTransferCallback(
            TransferCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) {
        callbackExecutor.executePlanned(
                provider(),
                PaymentOperation.TRANSFER,
                context == null ? null : context.getPaymentTransactionId(),
                context == null ? null : context.getTransactionNo(),
                request,
                response,
                snapshot -> transferCompletion(context, request, snapshot),
                this::acknowledgement);
    }

    private ProviderCallbackExecutor.CallbackCompletion collectionCompletion(
            CollectionCallbackContext context,
            HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        String reference = PaymentErrorSanitizer.transactionNo(context == null ? null : context.getTransactionNo());
        String phase = "CONTEXT_VALIDATE";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CONTEXT_VALIDATE",
                    PaymentProvider.SHPAY, PaymentOperation.COLLECTION, reference);
            if (context == null) {
                throw invalid(
                        "SHPay Collection Callback context is missing", null);
            }
            if (context.getConfig() == null) {
                throw invalid(
                        "SHPay Collection Callback config is missing", null);
            }
            phase = "CALLBACK_VERIFY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_VERIFY",
                    PaymentProvider.SHPAY, PaymentOperation.COLLECTION, reference);
            Map<String, String> fields = verifiedCallback(
                    context.getTransactionNo(),
                    context.getProviderTransactionNo(),
                    context.getConfig().getSecret(),
                    "PAYIN",
                    request,
                    snapshot);
            phase = "RESULT_MAPPING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=RESULT_MAPPING",
                    PaymentProvider.SHPAY, PaymentOperation.COLLECTION, reference);
            String status = required(fields, "transStatus");
            // 处理中、失败或退款通知只记录投递事实，当前范围不据此自动冲正充值。
            if (!"SUCCESS".equals(status)) {
                if (!"PROCESSING".equals(status)
                        && !"FAIL".equals(status)
                        && !"REFUNDED".equals(status)) {
                    throw invalid("CALLBACK_STATUS_INVALID", null);
                }
                return new ProviderCallbackExecutor.CallbackCompletion(
                        ProviderCallbackLogResult.RECORDED,
                        status);
            }
            // 每笔可应用付款都必须有 reference；父交易 transNo 相同也可能是不同的 REPEAT 付款。
            String paymentNo = required(fields, "reference");
            String initialAmount = fields.get("transAmt");
            String repeatAmount = fields.get("paymentAmount");
            boolean initial = initialAmount != null && !initialAmount.isEmpty();
            boolean repeat = repeatAmount != null && !repeatAmount.isEmpty();
            if (initial == repeat) {
                throw invalid("COLLECTION_PAYMENT_AMOUNT_FIELDS_INVALID", null);
            }
            VerifiedPaymentSubTransaction command = new VerifiedPaymentSubTransaction(
                    PaymentOperation.COLLECTION,
                    context.getTransactionNo(),
                    initial ? PaymentSubTransactionType.INITIAL
                            : PaymentSubTransactionType.REPEAT,
                    PaymentSubTransactionOutcome.SUCCEEDED,
                    required(fields, "transNo"),
                    paymentNo,
                    callbackAmount(initial ? initialAmount : repeatAmount),
                    PaymentCompletionSource.PROVIDER,
                    null,
                    null);
            phase = "BUSINESS_APPLY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=BUSINESS_APPLY",
                    PaymentProvider.SHPAY, PaymentOperation.COLLECTION, reference);
            PaymentSubTransactionResult result = subTransactions.apply(command);
            return completion(result);
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SHPAY, PaymentOperation.COLLECTION, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SHPAY, PaymentOperation.COLLECTION, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private ProviderCallbackExecutor.CallbackCompletion transferCompletion(
            TransferCallbackContext context,
            HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        String reference = PaymentErrorSanitizer.transactionNo(context == null ? null : context.getTransactionNo());
        String phase = "CONTEXT_VALIDATE";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CONTEXT_VALIDATE",
                    PaymentProvider.SHPAY, PaymentOperation.TRANSFER, reference);
            if (context == null) {
                throw invalid(
                        "SHPay Transfer Callback context is missing", null);
            }
            if (context.getConfig() == null) {
                throw invalid(
                        "SHPay Transfer Callback config is missing", null);
            }
            if (context.getAmount() == null) {
                throw invalid(
                        "SHPay Transfer Callback expected Amount is missing",
                        null);
            }
            phase = "CALLBACK_VERIFY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_VERIFY",
                    PaymentProvider.SHPAY, PaymentOperation.TRANSFER, reference);
            Map<String, String> fields = verifiedCallback(
                    context.getTransactionNo(),
                    context.getProviderTransactionNo(),
                    context.getConfig().getSecret(),
                    "PAYOUT",
                    request,
                    snapshot);
            phase = "RESULT_MAPPING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=RESULT_MAPPING",
                    PaymentProvider.SHPAY, PaymentOperation.TRANSFER, reference);
            String status = required(fields, "transStatus");
            if ("PROCESSING".equals(status)) {
                return new ProviderCallbackExecutor.CallbackCompletion(
                        ProviderCallbackLogResult.RECORDED, status);
            }
            PaymentSubTransactionOutcome outcome = switch (status) {
                case "SUCCESS" -> PaymentSubTransactionOutcome.SUCCEEDED;
                case "FAIL" -> PaymentSubTransactionOutcome.FAILED;
                default -> throw invalid("TRANSFER_CALLBACK_STATUS_INVALID", null);
            };
            BigDecimal amount = callbackAmount(required(fields, "transAmt"));
            if (!(amount != null && amount.signum() > 0 && DecimalUtils.hasAtMostDecimalPlaces(amount, 0))) {
                throw invalid("TRANSFER_CALLBACK_AMOUNT_NOT_INTEGER", null);
            }
            if (amount.compareTo(context.getAmount()) != 0) {
                throw invalid(
                        "SHPay Transfer Callback Provider Amount does not match expected Amount",
                        null);
            }
            VerifiedPaymentSubTransaction command = new VerifiedPaymentSubTransaction(
                    PaymentOperation.TRANSFER,
                    context.getTransactionNo(),
                    null,
                    outcome,
                    required(fields, "transNo"),
                    required(fields, "reference"),
                    amount,
                    PaymentCompletionSource.PROVIDER,
                    null,
                    null);
            phase = "BUSINESS_APPLY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=BUSINESS_APPLY",
                    PaymentProvider.SHPAY, PaymentOperation.TRANSFER, reference);
            PaymentSubTransactionResult result = subTransactions.apply(command);
            return completion(result);
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SHPAY, PaymentOperation.TRANSFER, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SHPAY, PaymentOperation.TRANSFER, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private Map<String, String> verifiedCallback(
            String transactionNo,
            String expectedProviderTransactionNo,
            String secret,
            String event,
            HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        PaymentOperation operation = "PAYIN".equals(event) ? PaymentOperation.COLLECTION : PaymentOperation.TRANSFER;
        String phase = "TRANSPORT_VALIDATE";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=TRANSPORT_VALIDATE",
                    PaymentProvider.SHPAY, operation, reference);

            if (request == null) {
                throw new ShPayProtocolException(
                        "SHPay Callback request is missing");
            }
            if (!"POST".equalsIgnoreCase(request.getMethod())) {
                throw new ShPayProtocolException(
                        "SHPay Callback HTTP method must be POST");
            }
            if (request.getContentType() == null
                    || !request.getContentType()
                    .toLowerCase(java.util.Locale.ROOT)
                    .startsWith("application/json")) {
                throw new ShPayProtocolException(
                        "SHPay Callback Content Type must be application/json");
            }
            if (transactionNo == null || transactionNo.isBlank()) {
                throw new ShPayProtocolException(
                        "SHPay Callback Payment Transaction Number is missing");
            }
            if (secret == null || secret.isBlank()) {
                throw new ShPayProtocolException(
                        "SHPay Callback Secret is missing");
            }
            if (snapshot == null) {
                throw new ShPayProtocolException(
                        "SHPay Callback request snapshot is missing");
            }
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=TRANSPORT_VALIDATE",
                    PaymentProvider.SHPAY, operation, reference);
            phase = "CALLBACK_PARSE";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    PaymentProvider.SHPAY, operation, reference);
            Map<String, String> fields = new LinkedHashMap<>(
                    snapshot.requireSingleValueFields());
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    PaymentProvider.SHPAY, operation, reference);
            phase = "SIGNATURE_VERIFY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    PaymentProvider.SHPAY, operation, reference);
            if (!signer.verify(
                    callbackSignedFields(fields),
                    secret,
                    required(fields, "sign"))) {
                throw new ShPayProtocolException("CALLBACK_SIGNATURE_INVALID");
            }
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    PaymentProvider.SHPAY, operation, reference);
            phase = "FIELD_BINDING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    PaymentProvider.SHPAY, operation, reference);
            requireEqual(fields, "event", event);
            requireEqual(fields, "outTradeNo", transactionNo);
            String providerTransactionNo = required(fields, "transNo");
            if (expectedProviderTransactionNo != null
                    && !expectedProviderTransactionNo.equals(
                    providerTransactionNo)) {
                throw new ShPayProtocolException(
                        "PROVIDER_TRANSACTION_NUMBER_MISMATCH");
            }
            required(fields, "completionTime");
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    PaymentProvider.SHPAY, operation, reference);
            return fields;
        } catch (ShPayProtocolException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SHPAY, operation, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));

            throw invalid(exception.getMessage(), exception);
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SHPAY, operation, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SHPAY, operation, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private Map<String, String> callbackSignedFields(
            Map<String, String> fields) {
        Map<String, String> signedFields = new LinkedHashMap<>();
        CALLBACK_SIGNED_FIELD_NAMES.forEach(name ->
                signedFields.put(name, fields.get(name)));
        return signedFields;
    }

    private LinkedHashMap<String, String> commonInitiationFields(
            String mchId,
            String appId,
            String transactionNo,
            URI callbackUrl,
            BigDecimal amount,
            String description) throws ShPayProtocolException {
        long merchant = positiveLong(
                mchId, "SHPay Initiation Merchant ID is invalid");
        long application = positiveLong(
                appId, "SHPay Initiation App ID is invalid");
        if (transactionNo == null || transactionNo.isBlank()) {
            throw new ShPayProtocolException(
                    "SHPay Initiation Payment Transaction Number is missing");
        }
        if (callbackUrl == null || !callbackUrl.isAbsolute()) {
            throw new ShPayProtocolException(
                    "SHPay Initiation Callback URL is invalid");
        }
        if (amount == null || amount.signum() <= 0
                || !DecimalUtils.hasAtMostDecimalPlaces(amount)
                || amount.precision() - amount.scale() > 17) {
            throw new ShPayProtocolException(
                    "SHPay Initiation Amount is invalid");
        }
        if (description == null || description.isBlank()) {
            throw new ShPayProtocolException(
                    "SHPay Initiation Description is missing");
        }
        LinkedHashMap<String, String> signed = new LinkedHashMap<>();
        signed.put("mchtId", Long.toString(merchant));
        signed.put("appId", Long.toString(application));
        signed.put("requestTime", DATE_FORMATTER.format(clock.instant()));
        signed.put("notifyUrl", callbackUrl.toString());
        signed.put("signType", SIGN_TYPE);
        signed.put("transAmt", DecimalUtils.toTrimmedString(amount, 2));
        signed.put("outTradeNo", transactionNo);
        signed.put("subject", description);
        return signed;
    }

    private String initiationBody(
            LinkedHashMap<String, String> fields,
            String secret) throws ShPayProtocolException {
        if (secret == null || secret.isBlank()) {
            throw new ShPayProtocolException(
                    "SHPay Initiation Secret is missing");
        }
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        fields.forEach(body::put);
        body.put("mchtId", positiveLong(
                fields.get("mchtId"),
                "SHPay Initiation Merchant ID is invalid"));
        body.put("appId", positiveLong(
                fields.get("appId"),
                "SHPay Initiation App ID is invalid"));
        body.put("sign", signer.sign(fields, secret));
        try {
            return objectMapper.writeValueAsString(body);
        } catch (IOException exception) {
            throw new ShPayProtocolException(
                    "INITIATION_JSON_INVALID", exception);
        }
    }

    /**
     * 先取得订单查询许可，再发送签名查询并核对返回的本地交易号及 Provider 编号。
     * <p>该查询响应没有回调签名可验，不能把 HTTP 和字段绑定检查记录成已完成回调验签。</p>
     */
    private JsonNode queryOrder(
            String queryType,
            PaymentQueryConfig config,
            String transactionNo,
            String providerTransactionNo) throws PaymentQueryException,
            ShPayProtocolException {
        long started = System.nanoTime();
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        String phase = "REQUEST_VALIDATE";
        try {
            if (transactionNo == null || transactionNo.isBlank()) {
                throw new ShPayProtocolException("QUERY_TRANSACTION_MISSING");
            }
            phase = "RATE_LIMIT";
            LOGGER.debug("event=payment.query.step provider={} queryType={} transactionNo={} phase={}", provider(), queryType, reference, phase);
            QueryRateLimitDecision decision = orderQueryRateLimiter.acquire(
                    transactionNo);
            if (decision == null) {
                throw new ShPayProtocolException("QUERY_RATE_LIMIT_RESULT_MISSING");
            }
            if (!decision.isAllowed()) {
                throw new PaymentOrderQueryRateLimitedException(
                        decision.getRemaining());
            }
            phase = "REQUEST_BUILD";
            LOGGER.debug("event=payment.query.step provider={} queryType={} transactionNo={} phase={}", provider(), queryType, reference, phase);
            LinkedHashMap<String, String> fields = queryIdentityFields(config);
            fields.put("outTradeNo", transactionNo);
            phase = "REQUEST_SIGN";
            LOGGER.debug("event=payment.query.step provider={} queryType={} transactionNo={} phase={}", provider(), queryType, reference, phase);
            fields.put("sign", signer.sign(fields, config.getSecret()));
            ProviderHttpResponse response;
            try {
                phase = "REQUEST_ENCODE";
                URI endpoint = queryUri(config.getEndpoint(), fields);
                phase = "HTTP_EXCHANGE";
                response = executeQueryHttp(endpoint, queryType, reference, null);
            } catch (PaymentProviderTransportException exception) {
                throw queryFailure("ORDER_QUERY_FAILED", exception);
            }
            phase = "RESPONSE_PROCESS";
            JsonNode result = successfulResult(response, queryType, reference, null);
            phase = "RESPONSE_BIND";
            LOGGER.debug("event=payment.query.step provider={} queryType={} transactionNo={} phase={}", provider(), queryType, reference, phase);
            requireText(result, "outTradeNo", transactionNo);
            String actualProviderTransactionNo = requiredText(result, "transNo");
            if (providerTransactionNo != null
                    && !providerTransactionNo.equals(actualProviderTransactionNo)) {
                throw new ShPayProtocolException(
                        "QUERY_PROVIDER_TRANSACTION_MISMATCH");
            }
            return result;
        } catch (PaymentQueryException | ShPayProtocolException exception) {
            logQueryFailure(queryType, reference, null, phase, started, exception);
            throw exception;
        } catch (RuntimeException exception) {
            logQueryFailure(queryType, reference, null, phase, started, exception);
            throw exception;
        }
    }

    private LinkedHashMap<String, String> queryIdentityFields(
            PaymentQueryConfig config) throws ShPayProtocolException {
        if (config == null) {
            throw new ShPayProtocolException("SHPay Query config is missing");
        }
        if (config.getEndpoint() == null) {
            throw new ShPayProtocolException("SHPay Query Endpoint is missing");
        }
        if (config.getSecret() == null || config.getSecret().isBlank()) {
            throw new ShPayProtocolException("SHPay Query Secret is missing");
        }
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mchtId", Long.toString(positiveLong(
                config.getMchId(), "SHPay Query Merchant ID is invalid")));
        fields.put("appId", Long.toString(positiveLong(
                config.getAppId(), "SHPay Query App ID is invalid")));
        fields.put("requestTime", DATE_FORMATTER.format(clock.instant()));
        fields.put("signType", SIGN_TYPE);
        return fields;
    }

    private PaymentQueryConfig requireQueryConfig(MchBalanceQueryRequest request)
            throws PaymentQueryException {
        if (request == null) {
            throw queryFailure(
                    "BALANCE_QUERY_CONFIG_INVALID",
                    new ShPayProtocolException(
                            "SHPay Mch Balance Query request is missing"));
        }
        if (request.getConfig() == null) {
            throw queryFailure(
                    "BALANCE_QUERY_CONFIG_INVALID",
                    new ShPayProtocolException(
                            "SHPay Query config is missing"));
        }
        return request.getConfig();
    }

    private URI queryUri(URI endpoint, Map<String, String> fields)
            throws ShPayProtocolException {
        requireProviderEndpoint(endpoint);
        String query = fields.entrySet().stream()
                .map(entry -> URLEncoder.encode(
                        entry.getKey(), StandardCharsets.UTF_8)
                        + "=" + URLEncoder.encode(
                        entry.getValue(), StandardCharsets.UTF_8))
                .collect(java.util.stream.Collectors.joining("&"));
        try {
            return URI.create(endpoint
                    + (endpoint.getQuery() == null ? "?" : "&") + query);
        } catch (IllegalArgumentException exception) {
            throw new ShPayProtocolException("QUERY_ENDPOINT_INVALID", exception);
        }
    }

    private void requireProviderEndpoint(URI endpoint)
            throws ShPayProtocolException {
        String scheme = endpoint == null ? null : endpoint.getScheme();
        String host = endpoint == null ? null : endpoint.getHost();
        boolean secure = "https".equalsIgnoreCase(scheme);
        boolean developmentLoopback = "http".equalsIgnoreCase(scheme)
                && isLoopbackHost(host);
        if (endpoint == null
                || !endpoint.isAbsolute()
                || (!secure && !developmentLoopback)
                || host == null
                || endpoint.getRawUserInfo() != null
                || endpoint.getRawFragment() != null) {
            throw new ShPayProtocolException("PAYMENT_ENDPOINT_INVALID");
        }
    }

    private boolean isLoopbackHost(String host) {
        return "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "[::1]".equals(host)
                || "::1".equals(host);
    }

    private ProviderHttpResponse executeQueryHttp(
            URI endpoint, String queryType, String transactionNo, Long channelId)
            throws PaymentProviderTransportException {
        long started = System.nanoTime();
        LOGGER.info("event=payment.query.http.started provider={} queryType={} transactionNo={} paymentChannelId={} "
                + "method=GET endpoint={}",
                provider(), queryType, transactionNo, channelId, PaymentErrorSanitizer.endpoint(endpoint));
        ProviderHttpResponse response = httpClient.get(endpoint);
        LOGGER.info("event=payment.query.http.received provider={} queryType={} transactionNo={} "
                + "paymentChannelId={} httpStatus={} contentType={} bodyBytes={} bodySha256={} elapsedMs={}",
                provider(), queryType, transactionNo, channelId,
                response == null ? null : response.getStatusCode(),
                response == null ? "missing" : PaymentErrorSanitizer.sanitize(response.getContentType(), "missing"),
                response == null ? null : response.getBodyBytes(), response == null ? null : response.getBodySha256(),
                (System.nanoTime() - started) / 1_000_000);
        return response;
    }

    private void logQueryFailure(
            String queryType, String transactionNo, Long channelId, String phase, long started, Exception exception) {
        if (exception instanceof PaymentOrderQueryRateLimitedException limited) {
            LOGGER.info("event=payment.query.stopped provider={} queryType={} transactionNo={} "
                    + "queryResult=RATE_LIMITED retryAfterMs={}",
                    provider(), queryType, transactionNo, limited.getRetryAfter().toMillis());
            return;
        }
        Throwable detail = exception.getCause() == null ? exception : exception.getCause();
        var logger = exception instanceof RuntimeException || exception instanceof PaymentProviderTransportException
                || detail instanceof PaymentProviderTransportException ? LOGGER.atError() : LOGGER.atWarn();
        logger.log("event=payment.query.failed provider={} queryType={} transactionNo={} paymentChannelId={} "
                + "phase={} reason={} elapsedMs={} stack={}",
                provider(), queryType, transactionNo, channelId, phase, PaymentErrorSanitizer.reason(detail),
                (System.nanoTime() - started) / 1_000_000, PaymentErrorSanitizer.stackTrace(exception));
    }

    private JsonNode successfulResult(
            ProviderHttpResponse response, String queryType, String transactionNo, Long channelId)
            throws ShPayProtocolException {
        String phase = response == null || response.getBody() == null ? "RESPONSE_VALIDATE"
                : response.getStatusCode() < 200 || response.getStatusCode() >= 300 ? "HTTP_STATUS" : "RESPONSE_PARSE";
        try {
            LOGGER.debug("event=payment.query.step provider={} queryType={} transactionNo={} paymentChannelId={} phase={}",
                    provider(), queryType, transactionNo, channelId, phase);
            JsonNode root = responseRoot(response);
            phase = "PROVIDER_RESULT";
            JsonNode success = requiredSuccessFlag(root);
            if (!success.booleanValue()) {
                LOGGER.warn("event=payment.query.provider.rejected provider={} queryType={} transactionNo={} "
                        + "paymentChannelId={} responseVerified=false providerCode={} providerReason={}",
                        provider(), queryType, transactionNo, channelId,
                        PaymentErrorSanitizer.sanitize(root.path("code").asText(null), "missing"),
                        PaymentErrorSanitizer.sanitize(root.path("message").asText(null), "missing"));
                throw new ShPayProtocolException("SHPay Provider rejected the query");
            }
            if (!root.path("result").isObject()) {
                throw new ShPayProtocolException("SHPay Provider response Result is missing");
            }
            return root.path("result");
        } catch (ShPayProtocolException exception) {
            LOGGER.warn("event=payment.query.response.invalid provider={} queryType={} transactionNo={} "
                    + "paymentChannelId={} phase={} reason={} stack={}",
                    provider(), queryType, transactionNo, channelId, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private JsonNode successfulInitiationResult(
            ProviderHttpResponse response, String transactionNo, PaymentOperation operation)
            throws ShPayProtocolException, PaymentInitiationRejectedException {
        JsonNode root = responseRoot(response);
        JsonNode success = requiredSuccessFlag(root);
        if (!success.booleanValue()) {
            JsonNode message = root.get("message");
            LOGGER.warn("event=payment.provider.rejected provider={} operation={} transactionNo={} "
                    + "phase=PROVIDER_RESULT providerSuccess=false providerCode={} providerReason={}",
                    provider(), operation, transactionNo,
                    PaymentErrorSanitizer.sanitize(root.path("code").asText(null), "missing"),
                    PaymentErrorSanitizer.sanitize(message == null || message.isNull() ? null : message.asText(), "missing"));
            throw new PaymentInitiationRejectedException(
                    "PROVIDER_REJECTED",
                    message == null || message.isNull()
                            ? null : message.asText(),
                    null);
        }
        if (!root.path("result").isObject()) {
            throw new ShPayProtocolException(
                    "SHPay Provider response Result is missing");
        }
        return root.path("result");
    }

    private JsonNode requiredSuccessFlag(JsonNode root)
            throws ShPayProtocolException {
        JsonNode success = root == null ? null : root.get("success");
        if (success == null || !success.isBoolean()) {
            throw new ShPayProtocolException(
                    "SHPay Provider response Success flag is missing or invalid");
        }
        return success;
    }

    private JsonNode responseRoot(ProviderHttpResponse response)
            throws ShPayProtocolException {
        if (response == null) {
            throw new ShPayProtocolException(
                    "SHPay Provider HTTP response is missing");
        }
        if (response.getBody() == null) {
            throw new ShPayProtocolException(
                    "SHPay Provider HTTP response body is missing");
        }
        if (response.getStatusCode() < 200
                || response.getStatusCode() >= 300) {
            throw new ShPayProtocolException(
                    "SHPay Provider HTTP status is not successful: " + response.getStatusCode());
        }
        try {
            JsonNode root = objectMapper.readerFor(JsonNode.class)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .readTree(response.getBody());
            if (root == null || !root.isObject()) {
                throw new ShPayProtocolException(
                        "SHPay Provider response JSON structure is invalid");
            }
            return root;
        } catch (IOException exception) {
            throw new ShPayProtocolException(
                    "SHPay Provider response JSON structure is invalid",
                    exception);
        }
    }

    private ProviderCallbackExecutor.CallbackCompletion completion(
            PaymentSubTransactionResult result) {
        if (result == null) {
            throw new PaymentChannelStrategyContractException(
                    "Payment Sub-Transaction Result is missing");
        }
        if (result.getStatus() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Payment Sub-Transaction Result Status is missing");
        }
        return switch (result.getStatus()) {
            case APPLIED -> new ProviderCallbackExecutor.CallbackCompletion(
                    ProviderCallbackLogResult.APPLIED,
                    "APPLIED",
                    result.getSubTransactionId());
            case DUPLICATE -> new ProviderCallbackExecutor.CallbackCompletion(
                    ProviderCallbackLogResult.DUPLICATE,
                    "DUPLICATE",
                    result.getSubTransactionId());
            case CONFLICT -> new ProviderCallbackExecutor.CallbackCompletion(
                    ProviderCallbackLogResult.CONFLICT,
                    "CONFLICT",
                    result.getSubTransactionId());
        };
    }

    private ProviderCallbackExecutor.Acknowledgement acknowledgement(
            ProviderCallbackLogResult result) {
        return switch (result) {
            case APPLIED, RECORDED, DUPLICATE ->
                    new ProviderCallbackExecutor.Acknowledgement(200, "SUCCESS");
            case INVALID ->
                    new ProviderCallbackExecutor.Acknowledgement(400, "FAIL");
            case CONFLICT ->
                    new ProviderCallbackExecutor.Acknowledgement(409, "FAIL");
            case PROCESSING_FAILED ->
                    new ProviderCallbackExecutor.Acknowledgement(500, "FAIL");
        };
    }

    private BigDecimal callbackAmount(String value)
            throws InvalidPaymentCallbackException {
        try {
            BigDecimal amount = new BigDecimal(value);
            if (amount.signum() <= 0
                    || !DecimalUtils.hasAtMostDecimalPlaces(amount, 4)
                    || amount.precision() - amount.scale() > 17) {
                throw new NumberFormatException("SHPay amount precision invalid");
            }
            return amount;
        } catch (IllegalArgumentException exception) {
            throw invalid("CALLBACK_AMOUNT_INVALID", exception);
        }
    }

    private BigDecimal decimal(JsonNode node, String name, int maximumScale)
            throws ShPayProtocolException {
        try {
            BigDecimal value = new BigDecimal(requiredText(node, name));
            if (value.signum() < 0
                    || !DecimalUtils.hasAtMostDecimalPlaces(value, maximumScale)
                    || value.precision() - value.scale() > 17) {
                throw new NumberFormatException("Amount precision invalid");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            throw new ShPayProtocolException(
                    "PROVIDER_AMOUNT_INVALID_" + name, exception);
        }
    }

    private long positiveLong(String value, String diagnostic)
            throws ShPayProtocolException {
        try {
            long result = Long.parseLong(value);
            if (result <= 0) {
                throw new NumberFormatException("non-positive");
            }
            return result;
        } catch (RuntimeException exception) {
            throw new ShPayProtocolException(diagnostic, exception);
        }
    }

    private String required(Map<String, String> fields, String name)
            throws InvalidPaymentCallbackException {
        String value = fields == null ? null : fields.get(name);
        if (value == null || value.isBlank()) {
            throw invalid("REQUIRED_CALLBACK_FIELD_MISSING_" + name, null);
        }
        return value;
    }

    private String requiredText(JsonNode node, String name)
            throws ShPayProtocolException {
        JsonNode value = node == null ? null : node.get(name);
        if (value == null || value.isNull() || value.asText().isBlank()) {
            throw new ShPayProtocolException(
                    "REQUIRED_PROVIDER_FIELD_MISSING_" + name);
        }
        return value.asText();
    }

    private void requireEqual(
            Map<String, String> fields,
            String name,
            String expected) throws ShPayProtocolException,
            InvalidPaymentCallbackException {
        if (!expected.equals(required(fields, name))) {
            throw new ShPayProtocolException(
                    "PROVIDER_FIELD_MISMATCH_" + name);
        }
    }

    private void requireText(JsonNode node, String name, String expected)
            throws ShPayProtocolException {
        if (!expected.equals(requiredText(node, name))) {
            throw new ShPayProtocolException(
                    "PROVIDER_FIELD_MISMATCH_" + name);
        }
    }

    private URI secureUri(String value) throws ShPayProtocolException {
        try {
            URI result = URI.create(value);
            if (!result.isAbsolute()
                    || !"https".equalsIgnoreCase(result.getScheme())
                    || result.getHost() == null
                    || result.getRawUserInfo() != null) {
                throw new ShPayProtocolException("CHECKOUT_URL_INVALID");
            }
            return result;
        } catch (IllegalArgumentException exception) {
            throw new ShPayProtocolException(
                    "CHECKOUT_URL_INVALID", exception);
        }
    }

    private InvalidPaymentCallbackException invalid(
            String diagnostic, Throwable cause) {
        return new InvalidPaymentCallbackException(diagnostic, cause);
    }

    private PaymentQueryExecutionException queryFailure(
            String diagnostic, Throwable cause) {
        return new PaymentQueryExecutionException(diagnostic, cause);
    }

    /** SHPay 请求准备、响应解析或协议事实校验失败的内部异常。 */
    private static final class ShPayProtocolException extends Exception {
        private ShPayProtocolException(String message) {
            super(message);
        }

        private ShPayProtocolException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
