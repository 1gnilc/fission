package com.gnilc.fission.payment.strategy.provider.mchmd5;

import com.gnilc.common.utils.DecimalUtils;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.PaymentTransactionDataRules;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderFormCodec;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.callback.InvalidPaymentCallbackException;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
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
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.Value;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.Objects;

/**
 * MCH-MD5 支付通道的模板实现。
 *
 * <p>父类固定请求组装、签名、审计、外呼、验签、绑定和 Callback 收口顺序；
 * 子类通过时间点 Hook 或覆盖受保护步骤修改单次调用 Context。子类设置
 * {@code handled=true} 时可以接管流程，但仍必须满足公开方法的结果和审计后置条件。</p>
 */
public abstract class AbstractMchMd5PaymentChannelStrategy
        implements PaymentChannelStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            AbstractMchMd5PaymentChannelStrategy.class);
    private static final String VERSION = "1.0";
    private static final String SIGN_TYPE = "MD5";
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final TypeReference<LinkedHashMap<String, Object>> JSON_MAP =
            new TypeReference<>() {
            };

    private final ProviderInitiationExchange initiationExchange;
    private final PaymentProviderHttpClient httpClient;
    private final PaymentOrderQueryRateLimiter orderQueryRateLimiter;
    private final MchMd5Signer signer;
    private final ObjectMapper objectMapper;
    private final PaymentSubTransactionApplication subTransactions;
    private final ProviderCallbackExecutor callbackExecutor;
    private final Clock clock;

    protected AbstractMchMd5PaymentChannelStrategy(
            ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient,
            PaymentOrderQueryRateLimiter orderQueryRateLimiter,
            MchMd5Signer signer,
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

    /** 按固定模板发起代收，只有完整可信的成功结果才正常返回。 */
    @Override
    public final CollectionInitiationResult initiateCollection(
            CollectionInitiationRequest request)
            throws PaymentInitiationException {
        InitiationContext context = newInitiationContext(
                PaymentOperation.COLLECTION, request);
        long started = System.nanoTime();
        String phase = "REQUEST_PREPARE";
        LOGGER.info("event=payment.initiation.started provider={} operation={} transactionNo={}",
                provider(), context.getOperation(), safeTransactionNo(context));
        try {
            prepareCollectionRequest(context);
            phase = "PROVIDER_EXCHANGE";
            performInitiationExchange(context);
            phase = "RESPONSE_PROCESS";
            processCollectionResponse(context);
            phase = "RESULT_VALIDATE";
            var result = requireCollectionSuccessResult(context);
            LOGGER.info("event=payment.initiation.completed provider={} operation={} transactionNo={} "
                    + "outcome=ACCEPTED elapsedMs={}",
                    provider(), context.getOperation(), safeTransactionNo(context),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
            return result;
        } catch (PaymentInitiationException exception) {
            requireLegalInitiationFailure(context, exception);
            logInitiationFailure(context, phase, started, exception);
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.failed provider={} operation={} transactionNo={} phase={} "
                    + "outcome=ERROR reason={} elapsedMs={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    /** 按固定模板发起代付，并校验异常类型与实际执行阶段一致。 */
    @Override
    public final TransferInitiationResult initiateTransfer(
            TransferInitiationRequest request)
            throws PaymentInitiationException {
        InitiationContext context = newInitiationContext(
                PaymentOperation.TRANSFER, request);
        long started = System.nanoTime();
        String phase = "REQUEST_PREPARE";
        LOGGER.info("event=payment.initiation.started provider={} operation={} transactionNo={}",
                provider(), context.getOperation(), safeTransactionNo(context));
        try {
            prepareTransferRequest(context);
            phase = "PROVIDER_EXCHANGE";
            performInitiationExchange(context);
            phase = "RESPONSE_PROCESS";
            processTransferResponse(context);
            phase = "RESULT_VALIDATE";
            var result = requireTransferSuccessResult(context);
            LOGGER.info("event=payment.initiation.completed provider={} operation={} transactionNo={} "
                    + "outcome=ACCEPTED elapsedMs={}",
                    provider(), context.getOperation(), safeTransactionNo(context),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
            return result;
        } catch (PaymentInitiationException exception) {
            requireLegalInitiationFailure(context, exception);
            logInitiationFailure(context, phase, started, exception);
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.failed provider={} operation={} transactionNo={} phase={} "
                    + "outcome=ERROR reason={} elapsedMs={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                    PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    /** 查询代付订单；查询仅返回 Provider 事实，不改变提现状态。 */
    @Override
    public final TransferOrderQueryResult queryTransferOrder(
            TransferOrderQueryRequest request)
            throws PaymentQueryException {
        QueryContext context = newTransferOrderQueryContext(request);
        LOGGER.info("event=payment.query.started provider={} queryType=TRANSFER_ORDER transactionNo={} paymentChannelId={}",
                provider(), queryReference(context), queryChannelId(context));
        if (request != null && request.getConfig() == null) {
            LOGGER.info("event=payment.query.stopped provider={} queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} queryResult=UNSUPPORTED",
                    provider(), queryReference(context), queryChannelId(context));
            throw new UnsupportedPaymentQueryException();
        }
        try {
            var result = executeTransferOrderQuery(context);
            LOGGER.info("event=payment.query.completed provider={} queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} queryResult=SUCCEEDED paymentStatus={} elapsedMs={}",
                    provider(), queryReference(context), queryChannelId(context),
                    result.getStatus(),
                    (System.nanoTime() - context.executionState.started) / 1_000_000);
            return result;
        } catch (PaymentQueryException exception) {
            logQueryFailure(context, exception);
            requireLegalQueryFailure(context, exception);
            throw exception;
        } catch (RuntimeException exception) {
            logQueryFailure(context, exception);
            throw exception;
        }
    }

    /** 查询 Mch 余额；余额查询不占用订单查询限频窗口。 */
    @Override
    public final MchBalanceQueryResult queryMchBalance(
            MchBalanceQueryRequest request)
            throws PaymentQueryException {
        QueryContext context = newMchBalanceQueryContext(request);
        LOGGER.info("event=payment.query.started provider={} queryType=MCH_BALANCE transactionNo={} paymentChannelId={}",
                provider(), queryReference(context), queryChannelId(context));
        if (request != null && request.getConfig() == null) {
            LOGGER.info("event=payment.query.stopped provider={} queryType=MCH_BALANCE transactionNo={} "
                    + "paymentChannelId={} queryResult=UNSUPPORTED",
                    provider(), queryReference(context), queryChannelId(context));
            throw new UnsupportedPaymentQueryException();
        }
        try {
            var result = executeMchBalanceQuery(context);
            LOGGER.info("event=payment.query.completed provider={} queryType=MCH_BALANCE transactionNo={} "
                    + "paymentChannelId={} queryResult=SUCCEEDED paymentStatus={} elapsedMs={}",
                    provider(), queryReference(context), queryChannelId(context),
                    "notApplicable",
                    (System.nanoTime() - context.executionState.started) / 1_000_000);
            return result;
        } catch (PaymentQueryException exception) {
            logQueryFailure(context, exception);
            requireLegalQueryFailure(context, exception);
            throw exception;
        } catch (RuntimeException exception) {
            logQueryFailure(context, exception);
            throw exception;
        }
    }

    /** 供明确支持代收订单查询的子类复用完整查询模板。 */
    protected final CollectionOrderQueryResult executeCollectionOrderQuery(
            CollectionOrderQueryRequest request)
            throws PaymentQueryException {
        QueryContext context = newCollectionOrderQueryContext(request);
        LOGGER.info("event=payment.query.started provider={} queryType=COLLECTION_ORDER transactionNo={} "
                + "paymentChannelId={}",
                provider(), queryReference(context), queryChannelId(context));
        if (request != null && request.getConfig() == null) {
            LOGGER.info("event=payment.query.stopped provider={} queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} queryResult=UNSUPPORTED",
                    provider(), queryReference(context), queryChannelId(context));
            throw new UnsupportedPaymentQueryException();
        }
        try {
            var result = executeCollectionOrderQuery(context);
            LOGGER.info("event=payment.query.completed provider={} queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} queryResult=SUCCEEDED paymentStatus={} elapsedMs={}",
                    provider(), queryReference(context), queryChannelId(context),
                    result.getStatus(),
                    (System.nanoTime() - context.executionState.started) / 1_000_000);
            return result;
        } catch (PaymentQueryException exception) {
            logQueryFailure(context, exception);
            requireLegalQueryFailure(context, exception);
            throw exception;
        } catch (RuntimeException exception) {
            logQueryFailure(context, exception);
            throw exception;
        }
    }

    /** 处理代收 Callback，并在本方法内收口普通异常、日志和 ACK。 */
    @Override
    public final void handleCollectionCallback(
            CollectionCallbackContext operationContext,
            HttpServletRequest request,
            HttpServletResponse response) {
        CallbackContext context = minimumCallbackContext(
                PaymentOperation.COLLECTION, operationContext);
        callbackExecutor.executePlanned(
                provider(),
                PaymentOperation.COLLECTION,
                callbackPaymentTransactionId(context),
                callbackTransactionNo(context),
                request,
                response,
                snapshot -> toProviderCompletion(
                        executeCollectionCallback(context, snapshot)),
                this::callbackAcknowledgement);
    }

    /** 处理代付 Callback，并在本方法内收口普通异常、日志和 ACK。 */
    @Override
    public final void handleTransferCallback(
            TransferCallbackContext operationContext,
            HttpServletRequest request,
            HttpServletResponse response) {
        CallbackContext context = minimumCallbackContext(
                PaymentOperation.TRANSFER, operationContext);
        callbackExecutor.executePlanned(
                provider(),
                PaymentOperation.TRANSFER,
                callbackPaymentTransactionId(context),
                callbackTransactionNo(context),
                request,
                response,
                snapshot -> toProviderCompletion(
                        executeTransferCallback(context, snapshot)),
                this::callbackAcknowledgement);
    }

    /**
     * 签名前扩展点。子类可增删改请求字段或执行 Provider 特有校验。
     */
    protected void beforeInitiationSigning(InitiationContext context)
            throws PaymentInitiationException {
    }

    /** 响应验签后的扩展点，此时尚未完成业务字段绑定和结果映射。 */
    protected void afterInitiationResponseVerified(InitiationContext context)
            throws PaymentInitiationException {
    }

    /**
     * Callback 验签后的扩展点。子类可修改全部 Context 内容或接管后续处理。
     */
    protected void afterCallbackVerified(CallbackContext context)
            throws InvalidPaymentCallbackException {
    }

    /** 组装两个 Provider 共享的代收请求字段。 */
    protected void assembleCommonCollectionFields(InitiationContext context)
            throws MchMd5RequestValidationException {
        CollectionInitiationRequest request = collectionRequest(context);
        if (request == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 Collection request is missing");
        }
        if (request.getConfig() == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 Collection config is missing");
        }
        context.setEndpoint(request.getConfig().getEndpoint());
        context.setSecret(request.getConfig().getSecret());
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("version", VERSION);
        fields.put("mch_id", request.getConfig().getMchId());
        fields.put("notify_url", uriValue(request.getCallbackUrl()));
        fields.put("page_url", uriValue(request.getRedirectUrl()));
        fields.put("mch_order_no", request.getTransactionNo());
        fields.put("pay_type", request.getConfig().getProviderChannelCode());
        fields.put("trade_amount", formatCollectionAmount(request.getAmount()));
        fields.put("order_date", date(request.getInitiatedAt()));
        fields.put("goods_name", request.getDescription());
        context.setRequestFields(fields);
    }

    /** 组装两个 Provider 共享的代付请求字段。 */
    protected void assembleCommonTransferFields(InitiationContext context)
            throws MchMd5RequestValidationException {
        TransferInitiationRequest request = transferRequest(context);
        if (request == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 Transfer request is missing");
        }
        context.setEndpoint(request.getConfig().getEndpoint());
        context.setSecret(request.getConfig().getSecret());
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mch_id", request.getConfig().getMchId());
        fields.put("mch_transferId", request.getTransactionNo());
        fields.put("transfer_amount", formatTransferAmount(request.getAmount()));
        fields.put("apply_date", date(request.getInitiatedAt()));
        fields.put("bank_code", request.getRecipient().getProviderBankCode());
        fields.put("receive_name", request.getRecipient().getAccountHolder());
        fields.put("receive_account", request.getRecipient().getAccountNumber());
        fields.put("remark", request.getDescription());
        fields.put("back_url", uriValue(request.getCallbackUrl()));
        context.setRequestFields(fields);
    }

    protected void validateInitiationRequest(InitiationContext context)
            throws MchMd5RequestValidationException {
        requireSafeEndpoint(context.getEndpoint());
        requireNonBlank(context.getSecret(), "INITIATION_SECRET_MISSING");
        if (context.getRequestFields() == null
                || context.getRequestFields().isEmpty()) {
            throw new MchMd5RequestValidationException(
                    "INITIATION_FIELDS_MISSING");
        }
        for (Map.Entry<String, String> entry
                : context.getRequestFields().entrySet()) {
            requireNonBlank(entry.getKey(), "INITIATION_FIELD_NAME_INVALID");
            requireNonBlank(entry.getValue(),
                    "INITIATION_FIELD_VALUE_INVALID_" + entry.getKey());
        }
    }

    protected void signInitiation(InitiationContext context)
            throws MchMd5RequestValidationException {
        requireNonBlank(context.getSecret(), "INITIATION_SECRET_MISSING");
        context.getRequestFields().put("sign_type", SIGN_TYPE);
        context.getRequestFields().put(
                "sign", signer.sign(
                        context.getRequestFields(), context.getSecret()));
    }

    protected String encodeAndValidateRequestData(InitiationContext context)
            throws MchMd5RequestValidationException {
        String encoded = PaymentProviderFormCodec.encode(
                context.getRequestFields());
        try {
            PaymentTransactionDataRules.requireRequest(encoded);
        } catch (IllegalArgumentException exception) {
            throw new MchMd5RequestValidationException(
                    "INITIATION_REQUEST_DATA_INVALID", exception);
        }
        return encoded;
    }

    /**
     * 执行一次发起请求交换，并强制保持 Request-before-I/O、
     * Response-before-parse 的审计顺序。
     */
    protected final void performInitiationExchange(InitiationContext context)
            throws PaymentInitiationException {
        if (context.isHandled()) {
            return;
        }
        ProviderHttpResponse response;
        try {
            response = initiationExchange.execute(
                    provider(), context.getOperation(), transactionNo(context),
                    context.getEndpoint(),
                    context.getEncodedRequest());
        } catch (PaymentInitiationUncertainException exception) {
            context.executionState.markHttpIoStarted();
            throw exception;
        }
        context.executionState.markRequestRecorded();
        context.executionState.markHttpIoStarted();
        context.executionState.markResponseRecorded();
        context.setHttpResponse(response);
    }

    protected void parseInitiationResponse(InitiationContext context)
            throws MchMd5ProtocolException {
        context.setResponseFields(parseJsonResponse(context.getHttpResponse()));
    }

    protected void verifyInitiationResponse(InitiationContext context)
            throws MchMd5ProtocolException {
        verifySignedFields(
                context.getResponseFields(), context.getSecret(), true);
    }

    protected void validateCollectionResponseBinding(InitiationContext context)
            throws MchMd5ProtocolException {
        CollectionInitiationRequest request = collectionRequest(context);
        Map<String, String> fields = context.getResponseFields();
        requireEqual(fields, "mchId", request.getConfig().getMchId());
        requireEqual(fields, "mchOrderNo", request.getTransactionNo());
        requireAmount(fields, "oriAmount", request.getAmount());
        requireAmount(fields, "tradeAmount", request.getAmount());
        requireInstant(fields, "orderDate", request.getInitiatedAt());
    }

    protected void validateTransferResponseBinding(InitiationContext context)
            throws MchMd5ProtocolException {
        TransferInitiationRequest request = transferRequest(context);
        Map<String, String> fields = context.getResponseFields();
        requireEqual(fields, "mchId", request.getConfig().getMchId());
        requireEqual(fields, transferInitiationTransactionField(),
                request.getTransactionNo());
        requireAmount(fields, "transferAmount", request.getAmount());
        requireInstant(fields, "applyDate", request.getInitiatedAt());
    }

    protected String transferInitiationTransactionField() {
        return "merTransferId";
    }

    protected String transferOrderQueryTransactionField() {
        return "mchTransferId";
    }

    protected CollectionInitiationResult mapCollectionSuccessResult(
            InitiationContext context) throws MchMd5ProtocolException {
        return new CollectionInitiationResult(
                checkoutUrl(required(context.getResponseFields(), "payInfo")),
                required(context.getResponseFields(), "orderNo"));
    }

    protected TransferInitiationResult mapTransferSuccessResult(
            InitiationContext context) throws MchMd5ProtocolException {
        return new TransferInitiationResult(
                required(context.getResponseFields(), "tradeNo"));
    }

    protected void assembleCollectionOrderQueryFields(QueryContext context)
            throws MchMd5RequestValidationException {
        CollectionOrderQueryRequest request = collectionQueryRequest(context);
        requireCollectionQueryRequest(request);
        context.setEndpoint(request.getConfig().getEndpoint());
        context.setSecret(request.getConfig().getSecret());
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mch_id", request.getConfig().getMchId());
        fields.put("mch_order_no", request.getTransactionNo());
        context.setRequestFields(fields);
    }

    protected void assembleTransferOrderQueryFields(QueryContext context)
            throws MchMd5RequestValidationException {
        TransferOrderQueryRequest request = transferQueryRequest(context);
        requireTransferQueryRequest(request);
        context.setEndpoint(request.getConfig().getEndpoint());
        context.setSecret(request.getConfig().getSecret());
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mch_id", request.getConfig().getMchId());
        fields.put("mch_transferId", request.getTransactionNo());
        context.setRequestFields(fields);
    }

    protected void assembleMchBalanceQueryFields(QueryContext context)
            throws MchMd5RequestValidationException {
        MchBalanceQueryRequest request = mchBalanceQueryRequest(context);
        if (request == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 Mch Balance Query request is missing");
        }
        if (request.getConfig() == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 Mch Balance Query config is missing");
        }
        context.setEndpoint(request.getConfig().getEndpoint());
        context.setSecret(request.getConfig().getSecret());
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mch_id", request.getConfig().getMchId());
        context.setRequestFields(fields);
    }

    protected void validateQueryRequest(QueryContext context)
            throws MchMd5RequestValidationException {
        requireSafeEndpoint(context.getEndpoint());
        requireNonBlank(context.getSecret(), "QUERY_SECRET_MISSING");
        if (context.getRequestFields() == null
                || context.getRequestFields().isEmpty()) {
            throw new MchMd5RequestValidationException(
                    "QUERY_FIELDS_MISSING");
        }
        for (Map.Entry<String, String> entry
                : context.getRequestFields().entrySet()) {
            requireNonBlank(entry.getValue(),
                    "QUERY_FIELD_VALUE_INVALID_" + entry.getKey());
        }
    }

    protected void signQuery(QueryContext context)
            throws MchMd5RequestValidationException {
        requireNonBlank(context.getSecret(), "QUERY_SECRET_MISSING");
        context.getRequestFields().put("sign_type", SIGN_TYPE);
        context.getRequestFields().put(
                "sign", signer.sign(
                        context.getRequestFields(), context.getSecret()));
    }

    protected String encodeAndValidateQuery(QueryContext context)
            throws MchMd5RequestValidationException {
        String encoded = PaymentProviderFormCodec.encode(
                context.getRequestFields());
        try {
            PaymentTransactionDataRules.requireRequest(encoded);
        } catch (IllegalArgumentException exception) {
            throw new MchMd5RequestValidationException(
                    "QUERY_REQUEST_DATA_INVALID", exception);
        }
        return encoded;
    }

    protected void parseQueryResponse(QueryContext context)
            throws MchMd5ProtocolException {
        context.setResponseFields(parseJsonResponse(context.getHttpResponse()));
    }

    protected void verifyQueryResponse(QueryContext context)
            throws MchMd5ProtocolException {
        verifySignedFields(context.getResponseFields(), context.getSecret(), true);
    }

    protected void validateCommonQueryBinding(QueryContext context)
            throws MchMd5ProtocolException {
        requireEqual(
                context.getResponseFields(), "mchId", queryMchId(context));
    }

    protected void validateCollectionQueryBinding(QueryContext context)
            throws MchMd5ProtocolException {
        CollectionOrderQueryRequest request = collectionQueryRequest(context);
        Map<String, String> fields = context.getResponseFields();
        requireEqual(fields, "mchOrderNo", request.getTransactionNo());
        requireAmount(fields, "oriAmount", request.getAmount());
        requireInstant(fields, "orderDate", request.getInitiatedAt());
        requireProviderTransactionNo(
                request.getProviderTransactionNo(), required(fields, "orderNo"));
    }

    protected void validateTransferQueryBinding(QueryContext context)
            throws MchMd5ProtocolException {
        TransferOrderQueryRequest request = transferQueryRequest(context);
        Map<String, String> fields = context.getResponseFields();
        requireEqual(fields, transferOrderQueryTransactionField(),
                request.getTransactionNo());
        requireAmount(fields, "transferAmount", request.getAmount());
        requireInstant(fields, "applyDate", request.getInitiatedAt());
        requireProviderTransactionNo(
                request.getProviderTransactionNo(), required(fields, "tradeNo"));
    }

    protected CollectionOrderQueryResult mapCollectionQueryResult(
            QueryContext context) throws MchMd5ProtocolException {
        Map<String, String> fields = context.getResponseFields();
        CollectionOrderStatus status = switch (required(fields, "tradeResult")) {
            case "0" -> CollectionOrderStatus.UNPAID;
            case "1" -> CollectionOrderStatus.SUCCEEDED;
            case "2" -> CollectionOrderStatus.FAILED;
            default -> throw new MchMd5ProtocolException(
                    "COLLECTION_QUERY_STATUS_INVALID");
        };
        return new CollectionOrderQueryResult(
                status,
                required(fields, "orderNo"),
                decimal(fields, "oriAmount"),
                decimal(fields, "tradeAmount"));
    }

    protected TransferOrderQueryResult mapTransferQueryResult(
            QueryContext context) throws MchMd5ProtocolException {
        Map<String, String> fields = context.getResponseFields();
        TransferOrderStatus status = switch (required(fields, "tradeResult")) {
            case "0" -> TransferOrderStatus.ACCEPTED;
            case "1" -> TransferOrderStatus.SUCCEEDED;
            case "2" -> TransferOrderStatus.FAILED;
            case "3" -> TransferOrderStatus.REJECTED;
            case "4" -> TransferOrderStatus.PROCESSING;
            default -> throw new MchMd5ProtocolException(
                    "TRANSFER_QUERY_STATUS_INVALID");
        };
        return new TransferOrderQueryResult(
                status,
                required(fields, "tradeNo"),
                decimal(fields, "transferAmount"));
    }

    protected MchBalanceQueryResult mapMchBalanceQueryResult(
            QueryContext context) throws MchMd5ProtocolException {
        Map<String, String> fields = context.getResponseFields();
        return new MchBalanceQueryResult(
                decimal(fields, "amount"),
                decimal(fields, "frozenAmount"),
                decimal(fields, "availableAmount"));
    }

    protected void parseCallback(CallbackContext context)
            throws InvalidPaymentCallbackException {
        if (context.getRequestSnapshot() == null) {
            throw new InvalidPaymentCallbackException(
                    "CALLBACK_REQUEST_SNAPSHOT_MISSING", null);
        }
        context.setCallbackFields(new LinkedHashMap<>(
                context.getRequestSnapshot().requireSingleValueFields()));
    }

    protected void verifyCallback(CallbackContext context)
            throws MchMd5ProtocolException {
        verifySignedFields(
                context.getCallbackFields(), callbackSecret(context),
                context.getOperation() == PaymentOperation.COLLECTION);
    }

    protected void validateCollectionCallbackBinding(CallbackContext context)
            throws MchMd5ProtocolException {
        CollectionCallbackContext operationContext =
                collectionCallbackContext(context);
        Map<String, String> fields = context.getCallbackFields();
        requireEqual(fields, "tradeResult", "1");
        requireEqual(fields, "mchId",
                operationContext.getConfig().getMchId());
        requireEqual(fields, "mchOrderNo",
                operationContext.getTransactionNo());
        requireAmount(fields, "oriAmount", operationContext.getAmount());
        requireAmount(fields, "amount", operationContext.getAmount());
        requireProviderTransactionNo(
                operationContext.getProviderTransactionNo(),
                required(fields, "orderNo"));
    }

    protected void validateTransferCallbackBinding(CallbackContext context)
            throws MchMd5ProtocolException {
        TransferCallbackContext operationContext =
                transferCallbackContext(context);
        Map<String, String> fields = context.getCallbackFields();
        requireEqual(fields, "respCode", "SUCCESS");
        requireEqual(fields, "version", VERSION);
        requireEqual(fields, "merNo",
                operationContext.getConfig().getMchId());
        requireEqual(fields, "merTransferId",
                operationContext.getTransactionNo());
        requireAmount(fields, "transferAmount", operationContext.getAmount());
        requireProviderTransactionNo(
                operationContext.getProviderTransactionNo(),
                required(fields, "tradeNo"));
    }

    protected PaymentSubTransactionResult processCollectionCallback(
            CallbackContext context) throws MchMd5ProtocolException {
        String reference = PaymentErrorSanitizer.transactionNo(callbackTransactionNo(context));
        String phase = "RESULT_MAPPING";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=RESULT_MAPPING",
                    provider(), context.getOperation(), reference);
            CollectionCallbackContext operationContext =
                    collectionCallbackContext(context);
            Map<String, String> fields = context.getCallbackFields();
            String providerTransactionNo = required(fields, "orderNo");
            VerifiedPaymentSubTransaction command = new VerifiedPaymentSubTransaction(
                    PaymentOperation.COLLECTION,
                    operationContext.getTransactionNo(),
                    PaymentSubTransactionType.INITIAL,
                    PaymentSubTransactionOutcome.SUCCEEDED,
                    providerTransactionNo,
                    providerTransactionNo,
                    decimal(fields, "amount"),
                    PaymentCompletionSource.PROVIDER,
                    null,
                    null);
            phase = "BUSINESS_APPLY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=BUSINESS_APPLY",
                    provider(), context.getOperation(), reference);
            return subTransactions.apply(command);
        } catch (MchMd5ProtocolException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    protected PaymentSubTransactionResult processTransferCallback(
            CallbackContext context) throws MchMd5ProtocolException {
        String reference = PaymentErrorSanitizer.transactionNo(callbackTransactionNo(context));
        String phase = "RESULT_MAPPING";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=RESULT_MAPPING",
                    provider(), context.getOperation(), reference);
            TransferCallbackContext operationContext =
                    transferCallbackContext(context);
            Map<String, String> fields = context.getCallbackFields();
            String providerTransactionNo = required(fields, "tradeNo");
            VerifiedPaymentSubTransaction command = new VerifiedPaymentSubTransaction(
                    PaymentOperation.TRANSFER,
                    operationContext.getTransactionNo(),
                    null,
                    transferOutcome(required(fields, "tradeResult")),
                    providerTransactionNo,
                    providerTransactionNo,
                    decimal(fields, "transferAmount"),
                    PaymentCompletionSource.PROVIDER,
                    null,
                    null);
            phase = "BUSINESS_APPLY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=BUSINESS_APPLY",
                    provider(), context.getOperation(), reference);
            return subTransactions.apply(command);
        } catch (MchMd5ProtocolException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    protected int callbackHttpStatus(ProviderCallbackLogResult result) {
        return switch (result) {
            case APPLIED, RECORDED, DUPLICATE -> 200;
            case INVALID -> 400;
            case CONFLICT -> 409;
            case PROCESSING_FAILED -> 500;
        };
    }

    protected String callbackResponseBody(ProviderCallbackLogResult result) {
        return result == ProviderCallbackLogResult.APPLIED
                || result == ProviderCallbackLogResult.DUPLICATE
                ? "success" : "failure";
    }

    private ProviderCallbackExecutor.Acknowledgement callbackAcknowledgement(
            ProviderCallbackLogResult result) {
        return new ProviderCallbackExecutor.Acknowledgement(
                callbackHttpStatus(result), callbackResponseBody(result));
    }

    protected final PaymentInitiationNotSentException notSent(
            InitiationContext context,
            String diagnostic,
            Throwable cause) {
        requireHttpIoNotStarted(context);
        return new PaymentInitiationNotSentException(diagnostic, cause);
    }

    protected final PaymentInitiationUncertainException uncertain(
            InitiationContext context,
            String diagnostic,
            Throwable cause) {
        requireHttpIoStarted(context);
        return new PaymentInitiationUncertainException(diagnostic, cause);
    }

    protected final PaymentInitiationRejectedException rejected(
            InitiationContext context,
            String diagnostic,
            String providerReason,
            Throwable cause) {
        requireResponseVerifiedAndBound(context);
        LOGGER.warn("event=payment.provider.rejected provider={} operation={} transactionNo={} "
                + "phase=PROVIDER_RESULT code={} providerReason={}",
                provider(), context.getOperation(), safeTransactionNo(context),
                safe(diagnostic, "PROVIDER_REJECTED"), safe(providerReason, "missing"));
        return new PaymentInitiationRejectedException(
                diagnostic, providerReason, cause);
    }

    protected final PaymentQueryExecutionException queryExecutionFailure(
            QueryContext context,
            Throwable cause) {
        Objects.requireNonNull(context);
        return new PaymentQueryExecutionException(
                "PAYMENT_QUERY_EXECUTION_FAILED", cause);
    }

    private void prepareCollectionRequest(InitiationContext context)
            throws PaymentInitiationException {
        String phase = "REQUEST_BUILD";
        try {
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            assembleCommonCollectionFields(context);
            beforeInitiationSigning(context);
            if (context.isHandled()) {
                return;
            }
            phase = "REQUEST_VALIDATE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            validateInitiationRequest(context);
            phase = "REQUEST_SIGN";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            signInitiation(context);
            phase = "REQUEST_ENCODE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            context.setEncodedRequest(encodeAndValidateRequestData(context));
        } catch (MchMd5RequestValidationException exception) {
            LOGGER.warn("event=payment.request.invalid provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw notSent(context, "INITIATION_REQUEST_INVALID", exception);
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.step.failed provider={} operation={} transactionNo={} "
                    + "phase={} reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private void prepareTransferRequest(InitiationContext context)
            throws PaymentInitiationException {
        String phase = "REQUEST_BUILD";
        try {
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            assembleCommonTransferFields(context);
            beforeInitiationSigning(context);
            if (context.isHandled()) {
                return;
            }
            phase = "REQUEST_VALIDATE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            validateInitiationRequest(context);
            phase = "REQUEST_SIGN";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            signInitiation(context);
            phase = "REQUEST_ENCODE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            context.setEncodedRequest(encodeAndValidateRequestData(context));
        } catch (MchMd5RequestValidationException exception) {
            LOGGER.warn("event=payment.request.invalid provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw notSent(context, "INITIATION_REQUEST_INVALID", exception);
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.step.failed provider={} operation={} transactionNo={} "
                    + "phase={} reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private void processCollectionResponse(InitiationContext context)
            throws PaymentInitiationException {
        if (context.isHandled()) {
            return;
        }
        String phase = "RESPONSE_PARSE";
        try {
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            parseInitiationResponse(context);
            phase = "PROVIDER_CODE_CHECK";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            String respCode = requiredRespCode(context.getResponseFields());
            LOGGER.debug("event=payment.provider.code provider={} operation={} transactionNo={} providerCode={}",
                    provider(), context.getOperation(), safeTransactionNo(context), safe(respCode, "missing"));
            // Provider 文档明确 FAIL 不代表最终业务状态，因此不能记为拒绝。
            if ("FAIL".equals(respCode)) {
                throw uncertain(context, "PROVIDER_RESP_CODE_FAIL", null);
            }
            requireValue("SUCCESS", respCode, "RESP_CODE_INVALID");
            phase = "RESPONSE_VERIFY";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            verifyInitiationResponse(context);
            context.executionState.markResponseVerified();
            // Hook 只建立在可信签名之上，子类不能接触“伪已验签”响应。
            afterInitiationResponseVerified(context);
            if (context.isHandled()) {
                return;
            }
            phase = "RESPONSE_BIND";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            validateCollectionResponseBinding(context);
            context.executionState.markResponseBound();
            phase = "PROVIDER_RESULT";
            LOGGER.debug("event=payment.provider.result provider={} operation={} transactionNo={} phase={} "
                    + "tradeResult={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    safe(context.getResponseFields().get("tradeResult"), "missing"));
            String tradeResult = required(
                    context.getResponseFields(), "tradeResult");
            if ("1".equals(tradeResult)) {
                context.setResult(mapCollectionSuccessResult(context));
            } else {
                throw rejected(
                        context,
                        "PROVIDER_REJECTED",
                        context.getResponseFields().get("tradeMsg"),
                        null);
            }
        } catch (MchMd5ProtocolException exception) {
            LOGGER.warn("event=payment.response.invalid provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw uncertain(
                    context, "COLLECTION_RESPONSE_INVALID", exception);
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.step.failed provider={} operation={} transactionNo={} "
                    + "phase={} reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private void processTransferResponse(InitiationContext context)
            throws PaymentInitiationException {
        if (context.isHandled()) {
            return;
        }
        String phase = "RESPONSE_PARSE";
        try {
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            parseInitiationResponse(context);
            phase = "PROVIDER_CODE_CHECK";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            String respCode = requiredRespCode(context.getResponseFields());
            LOGGER.debug("event=payment.provider.code provider={} operation={} transactionNo={} providerCode={}",
                    provider(), context.getOperation(), safeTransactionNo(context), safe(respCode, "missing"));
            // FAIL 的业务含义不确定，Attempt 必须继续保持进行中。
            if ("FAIL".equals(respCode)) {
                throw uncertain(context, "PROVIDER_RESP_CODE_FAIL", null);
            }
            requireValue("SUCCESS", respCode, "RESP_CODE_INVALID");
            phase = "RESPONSE_VERIFY";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            verifyInitiationResponse(context);
            context.executionState.markResponseVerified();
            afterInitiationResponseVerified(context);
            if (context.isHandled()) {
                return;
            }
            phase = "RESPONSE_BIND";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation={} transactionNo={} phase={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase);
            validateTransferResponseBinding(context);
            context.executionState.markResponseBound();
            phase = "PROVIDER_RESULT";
            LOGGER.debug("event=payment.provider.result provider={} operation={} transactionNo={} phase={} "
                    + "tradeResult={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    safe(context.getResponseFields().get("tradeResult"), "missing"));
            // 只有验签和订单绑定都通过后，tradeResult 才能形成确定结论。
            switch (required(context.getResponseFields(), "tradeResult")) {
                case "0", "1", "4" -> context.setResult(
                        mapTransferSuccessResult(context));
                case "2", "3" -> throw rejected(
                        context,
                        "PROVIDER_REJECTED",
                        context.getResponseFields().get("errorMsg"),
                        null);
                default -> throw uncertain(
                        context, "INVALID_TRADE_RESULT", null);
            }
        } catch (MchMd5ProtocolException exception) {
            LOGGER.warn("event=payment.response.invalid provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw uncertain(
                    context, "TRANSFER_RESPONSE_INVALID", exception);
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.initiation.step.failed provider={} operation={} transactionNo={} "
                    + "phase={} reason={} stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context), phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private CollectionOrderQueryResult executeCollectionOrderQuery(
            QueryContext context) throws PaymentQueryException {
        prepareQuery(context, this::assembleCollectionOrderQueryFields);
        if (context.isHandled()) {
            queryStep(context, "HANDLED_RESULT_VALIDATE");
            return requireCollectionQuerySuccessResult(context);
        }
        acquireOrderQueryPermit(context);
        sendAndVerifyQuery(context);
        try {
            queryStep(context, "RESPONSE_BIND");
            validateCommonQueryBinding(context);
            validateCollectionQueryBinding(context);
            queryStep(context, "RESULT_MAPPING");
            context.setResult(mapCollectionQueryResult(context));
        } catch (MchMd5ProtocolException exception) {
            throw queryExecutionFailure(context, exception);
        }
        queryStep(context, "RESULT_VALIDATE");
        return requireCollectionQuerySuccessResult(context);
    }

    private TransferOrderQueryResult executeTransferOrderQuery(
            QueryContext context) throws PaymentQueryException {
        prepareQuery(context, this::assembleTransferOrderQueryFields);
        if (context.isHandled()) {
            queryStep(context, "HANDLED_RESULT_VALIDATE");
            return requireTransferQuerySuccessResult(context);
        }
        acquireOrderQueryPermit(context);
        sendAndVerifyQuery(context);
        try {
            queryStep(context, "RESPONSE_BIND");
            validateCommonQueryBinding(context);
            validateTransferQueryBinding(context);
            queryStep(context, "RESULT_MAPPING");
            context.setResult(mapTransferQueryResult(context));
        } catch (MchMd5ProtocolException exception) {
            throw queryExecutionFailure(context, exception);
        }
        queryStep(context, "RESULT_VALIDATE");
        return requireTransferQuerySuccessResult(context);
    }

    private MchBalanceQueryResult executeMchBalanceQuery(
            QueryContext context) throws PaymentQueryException {
        prepareQuery(context, this::assembleMchBalanceQueryFields);
        if (context.isHandled()) {
            queryStep(context, "HANDLED_RESULT_VALIDATE");
            return requireMchBalanceQuerySuccessResult(context);
        }
        sendAndVerifyQuery(context);
        try {
            queryStep(context, "RESPONSE_BIND");
            validateCommonQueryBinding(context);
            queryStep(context, "RESULT_MAPPING");
            context.setResult(mapMchBalanceQueryResult(context));
        } catch (MchMd5ProtocolException exception) {
            throw queryExecutionFailure(context, exception);
        }
        queryStep(context, "RESULT_VALIDATE");
        return requireMchBalanceQuerySuccessResult(context);
    }

    private void prepareQuery(
            QueryContext context,
            QueryAssembler assembler) throws PaymentQueryExecutionException {
        try {
            queryStep(context, "REQUEST_BUILD");
            assembler.assemble(context);
            if (context.isHandled()) {
                return;
            }
            queryStep(context, "REQUEST_VALIDATE");
            validateQueryRequest(context);
            queryStep(context, "REQUEST_SIGN");
            signQuery(context);
            queryStep(context, "REQUEST_ENCODE");
            context.setEncodedRequest(encodeAndValidateQuery(context));
        } catch (MchMd5RequestValidationException exception) {
            throw queryExecutionFailure(context, exception);
        }
    }

    /** 在订单查询外呼前占用共享窗口；后续失败也不释放许可，商户余额查询不使用此限频。 */
    protected final void acquireOrderQueryPermit(QueryContext context)
            throws PaymentOrderQueryRateLimitedException {
        // 限频必须先于 Provider I/O；即使后续查询失败也不释放本次窗口。
        queryStep(context, "RATE_LIMIT");
        QueryRateLimitDecision decision = orderQueryRateLimiter.acquire(
                transactionNo(context));
        if (!decision.isAllowed()) {
            context.executionState.markOrderQueryRateLimitDenied(
                    decision.getRemaining());
            throw new PaymentOrderQueryRateLimitedException(
                    decision.getRemaining());
        }
        context.executionState.markOrderQueryPermitAcquired();
        queryStep(context, "RATE_LIMIT_ALLOWED");
    }

    private void sendAndVerifyQuery(QueryContext context)
            throws PaymentQueryExecutionException {
        try {
            // 辅助查询不覆盖发起请求原文，也不直接改变支付业务状态。
            queryStep(context, "HTTP_EXCHANGE");
            context.executionState.markHttpIoStarted();
            long sent = System.nanoTime();
            LOGGER.info("event=payment.query.http.started provider={} queryType={} transactionNo={} "
                    + "paymentChannelId={} method=POST endpoint={}",
                    provider(), context.executionState.queryType, queryReference(context), queryChannelId(context),
                    PaymentErrorSanitizer.endpoint(context.getEndpoint()));
            ProviderHttpResponse response = httpClient.postForm(context.getEndpoint(), context.getEncodedRequest());
            context.setHttpResponse(response);
            LOGGER.info("event=payment.query.http.received provider={} queryType={} transactionNo={} "
                    + "paymentChannelId={} httpStatus={} contentType={} bodyBytes={} bodySha256={} elapsedMs={}",
                    provider(), context.executionState.queryType, queryReference(context), queryChannelId(context),
                    response == null ? null : response.getStatusCode(),
                    response == null ? "missing" : safe(response.getContentType(), "missing"),
                    response == null ? null : response.getBodyBytes(), response == null ? null : response.getBodySha256(),
                    (System.nanoTime() - sent) / 1_000_000);
            queryStep(context, "HTTP_STATUS");
            requireSuccessfulHttpResponse(response);
            queryStep(context, "RESPONSE_PARSE");
            parseQueryResponse(context);
            queryStep(context, "PROVIDER_RESULT");
            String code = requiredRespCode(context.getResponseFields());
            if (!"SUCCESS".equals(code)) {
                LOGGER.warn("event=payment.query.provider.rejected provider={} queryType={} transactionNo={} "
                        + "paymentChannelId={} responseVerified=false providerCode={} providerReason={}",
                        provider(), context.executionState.queryType, queryReference(context), queryChannelId(context),
                        safe(code, "missing"), safe(context.getResponseFields().get("errorMsg"), "missing"));
            }
            requireValue("SUCCESS", code, "QUERY_RESP_CODE_INVALID");
            queryStep(context, "RESPONSE_VERIFY");
            verifyQueryResponse(context);
            queryStep(context, "RESPONSE_VERIFIED");
        } catch (PaymentProviderTransportException | MchMd5ProtocolException exception) {
            throw queryExecutionFailure(context, exception);
        }
    }

    private CallbackCompletion executeCollectionCallback(
            CallbackContext context,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        String reference = PaymentErrorSanitizer.transactionNo(callbackTransactionNo(context));
        String phase = "CALLBACK_PARSE";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    provider(), context.getOperation(), reference);
            context.setRequestSnapshot(snapshot);
            parseCallback(context);
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    provider(), context.getOperation(), reference);
            phase = "SIGNATURE_VERIFY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    provider(), context.getOperation(), reference);
            verifyCallback(context);
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    provider(), context.getOperation(), reference);
            phase = "AFTER_VERIFIED";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=AFTER_VERIFIED",
                    provider(), context.getOperation(), reference);
            afterCallbackVerified(context);
            if (context.isHandled()) {
                LOGGER.debug("event=payment.callback.stage.handled provider={} operation={} transactionNo={} "
                        + "phase=AFTER_VERIFIED",
                        provider(), context.getOperation(), reference);
                return requireCallbackCompletion(context);
            }
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=AFTER_VERIFIED",
                    provider(), context.getOperation(), reference);
            phase = "FIELD_BINDING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    provider(), context.getOperation(), reference);
            validateCollectionCallbackBinding(context);
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    provider(), context.getOperation(), reference);
            phase = "RESULT_PROCESSING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=RESULT_PROCESSING",
                    provider(), context.getOperation(), reference);
            return completion(processCollectionCallback(context));
        } catch (MchMd5ProtocolException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw new InvalidPaymentCallbackException(
                    exception.getMessage(), exception);
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private CallbackCompletion executeTransferCallback(
            CallbackContext context,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        String reference = PaymentErrorSanitizer.transactionNo(callbackTransactionNo(context));
        String phase = "CALLBACK_PARSE";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    provider(), context.getOperation(), reference);
            context.setRequestSnapshot(snapshot);
            parseCallback(context);
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    provider(), context.getOperation(), reference);
            phase = "SIGNATURE_VERIFY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    provider(), context.getOperation(), reference);
            verifyCallback(context);
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    provider(), context.getOperation(), reference);
            phase = "AFTER_VERIFIED";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=AFTER_VERIFIED",
                    provider(), context.getOperation(), reference);
            afterCallbackVerified(context);
            if (context.isHandled()) {
                LOGGER.debug("event=payment.callback.stage.handled provider={} operation={} transactionNo={} "
                        + "phase=AFTER_VERIFIED",
                        provider(), context.getOperation(), reference);
                return requireCallbackCompletion(context);
            }
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=AFTER_VERIFIED",
                    provider(), context.getOperation(), reference);
            phase = "FIELD_BINDING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    provider(), context.getOperation(), reference);
            validateTransferCallbackBinding(context);
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    provider(), context.getOperation(), reference);
            phase = "RESULT_PROCESSING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=RESULT_PROCESSING",
                    provider(), context.getOperation(), reference);
            return completion(processTransferCallback(context));
        } catch (MchMd5ProtocolException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw new InvalidPaymentCallbackException(
                    exception.getMessage(), exception);
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider(), context.getOperation(), reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private CallbackCompletion completion(PaymentSubTransactionResult result) {
        if (result == null) {
            throw new PaymentChannelStrategyContractException(
                    "Payment Sub-Transaction Result is missing");
        }
        if (result.getStatus() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Payment Sub-Transaction Result Status is missing");
        }
        return switch (result.getStatus()) {
            case APPLIED -> new CallbackCompletion(
                    ProviderCallbackLogResult.APPLIED,
                    "APPLIED",
                    result.getSubTransactionId());
            case DUPLICATE -> new CallbackCompletion(
                    ProviderCallbackLogResult.DUPLICATE,
                    "DUPLICATE",
                    result.getSubTransactionId());
            case CONFLICT -> new CallbackCompletion(
                    ProviderCallbackLogResult.CONFLICT,
                    "CONFLICT",
                    result.getSubTransactionId());
        };
    }

    private ProviderCallbackExecutor.CallbackCompletion toProviderCompletion(
            CallbackCompletion completion) {
        return new ProviderCallbackExecutor.CallbackCompletion(
                completion.getLogResult(),
                completion.getSanitizedDiagnostic(),
                completion.getPaymentSubTransactionId());
    }

    private void requireSuccessfulHttpResponse(ProviderHttpResponse response)
            throws MchMd5ProtocolException {
        if (response == null) {
            throw new MchMd5ProtocolException(
                    "MchMd5 Provider HTTP response is missing");
        }
        if (response.getBody() == null) {
            throw new MchMd5ProtocolException(
                    "MchMd5 Provider HTTP response body is missing");
        }
        if (response.getStatusCode() < 200
                || response.getStatusCode() >= 300) {
            throw new MchMd5ProtocolException(
                    "MchMd5 Provider HTTP status is not successful: " + response.getStatusCode());
        }
    }

    private LinkedHashMap<String, String> parseJsonResponse(
            ProviderHttpResponse response) throws MchMd5ProtocolException {
        requireSuccessfulHttpResponse(response);
        if (response.getBody().isEmpty()) {
            throw new MchMd5ProtocolException(
                    "MchMd5 Provider HTTP response body is empty");
        }
        try {
            Map<String, Object> raw = objectMapper.readerFor(JSON_MAP)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .readValue(response.getBody());
            if (raw == null) {
                throw new MchMd5ProtocolException(
                        "MchMd5 Provider response structure is invalid");
            }
            LinkedHashMap<String, String> fields = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : raw.entrySet()) {
                Object value = entry.getValue();
                if (value == null) {
                    fields.put(entry.getKey(), null);
                } else if (value instanceof String
                        || value instanceof Number
                        || value instanceof Boolean) {
                    fields.put(entry.getKey(), value.toString());
                } else {
                    throw new MchMd5ProtocolException(
                            "MchMd5 Provider response structure is invalid");
                }
            }
            return fields;
        } catch (MchMd5ProtocolException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new MchMd5ProtocolException(
                    "MchMd5 Provider response structure is invalid",
                    exception);
        }
    }

    private void verifySignedFields(
            Map<String, String> fields,
            String secret,
            boolean requireSignType) throws MchMd5ProtocolException {
        String signType = fields.get("signType");
        if (requireSignType) {
            requireEqual(fields, "signType", SIGN_TYPE);
        } else if (signType != null && !SIGN_TYPE.equals(signType)) {
            throw new MchMd5ProtocolException(
                    "SIGNATURE_TYPE_INVALID");
        }
        String signature = required(fields, "sign");
        if (!signer.verify(fields, secret, signature)) {
            throw new MchMd5ProtocolException("SIGNATURE_INVALID");
        }
    }

    private CollectionInitiationResult requireCollectionSuccessResult(
            InitiationContext context) {
        requireInitiationAudit(context);
        if (!(context.getResult()
                instanceof CollectionInitiationResult result)) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Initiation Result is missing");
        }
        if (result.getCheckoutUrl() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Initiation Result Checkout URL is missing");
        }
        if (StringUtils.isBlank(result.getProviderTransactionNo())) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Initiation Result Provider Transaction Number is missing");
        }
        if (!isSafeCheckoutUrl(result.getCheckoutUrl())) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Initiation Result Checkout URL is invalid");
        }
        return result;
    }

    private TransferInitiationResult requireTransferSuccessResult(
            InitiationContext context) {
        requireInitiationAudit(context);
        if (!(context.getResult() instanceof TransferInitiationResult result)) {
            throw new PaymentChannelStrategyContractException(
                    "Transfer Initiation Result is missing");
        }
        if (StringUtils.isBlank(result.getProviderTransactionNo())) {
            throw new PaymentChannelStrategyContractException(
                    "Transfer Initiation Result Provider Transaction Number is missing");
        }
        return result;
    }

    private CollectionOrderQueryResult requireCollectionQuerySuccessResult(
            QueryContext context) {
        requireOrderQueryAudit(context);
        if (!(context.getResult()
                instanceof CollectionOrderQueryResult result)) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Order Query Result is missing");
        }
        if (result.getStatus() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Order Query Result Status is missing");
        }
        if (StringUtils.isBlank(result.getProviderTransactionNo())) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Order Query Result Provider Transaction Number is missing");
        }
        if (result.getOriginalAmount() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Order Query Result Original Amount is missing");
        }
        if (result.getPaidAmount() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Collection Order Query Result Paid Amount is missing");
        }
        return result;
    }

    private TransferOrderQueryResult requireTransferQuerySuccessResult(
            QueryContext context) {
        requireOrderQueryAudit(context);
        if (!(context.getResult() instanceof TransferOrderQueryResult result)) {
            throw new PaymentChannelStrategyContractException(
                    "Transfer Order Query Result is missing");
        }
        if (result.getStatus() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Transfer Order Query Result Status is missing");
        }
        if (StringUtils.isBlank(result.getProviderTransactionNo())) {
            throw new PaymentChannelStrategyContractException(
                    "Transfer Order Query Result Provider Transaction Number is missing");
        }
        if (result.getTransferAmount() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Transfer Order Query Result Transfer Amount is missing");
        }
        return result;
    }

    private MchBalanceQueryResult requireMchBalanceQuerySuccessResult(
            QueryContext context) {
        if (!(context.getResult() instanceof MchBalanceQueryResult result)) {
            throw new PaymentChannelStrategyContractException(
                    "Mch Balance Query Result is missing");
        }
        if (result.getTotalAmount() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Mch Balance Query Result Total Amount is missing");
        }
        if (result.getFrozenAmount() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Mch Balance Query Result Frozen Amount is missing");
        }
        if (result.getAvailableAmount() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Mch Balance Query Result Available Amount is missing");
        }
        return result;
    }

    private CallbackCompletion requireCallbackCompletion(
            CallbackContext context) {
        if (context.getCompletion() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Callback Completion is missing");
        }
        if (context.getCompletion().getLogResult() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Callback Completion Log Result is missing");
        }
        return context.getCompletion();
    }

    private void requireInitiationAudit(InitiationContext context) {
        if (!context.executionState.isRequestRecorded()
                || !context.executionState.isHttpIoStarted()
                || !context.executionState.isResponseRecorded()) {
            throw new PaymentChannelStrategyContractException(
                    "Initiation Exchange audit is incomplete");
        }
    }

    private void requireOrderQueryAudit(QueryContext context) {
        if (!context.executionState.isOrderQueryPermitAcquired()) {
            throw new PaymentChannelStrategyContractException(
                    "Order Query permit was not acquired");
        }
    }

    /** 用实际执行轨迹核对异常分类；未发送、不确定和可信拒绝分别要求不同证据，扩展点不能随意更换分类。 */
    private void requireLegalInitiationFailure(
            InitiationContext context,
            PaymentInitiationException exception) {
        // 用真实执行轨迹约束异常语义，避免子类把同一失败随意分类。
        boolean legal;
        if (exception instanceof PaymentInitiationNotSentException) {
            legal = !context.executionState.isHttpIoStarted();
        } else if (exception instanceof PaymentInitiationUncertainException) {
            legal = context.executionState.isHttpIoStarted();
        } else if (exception instanceof PaymentInitiationRejectedException) {
            legal = context.executionState.isResponseVerified()
                    && context.executionState.isResponseBound();
        } else {
            throw new PaymentChannelStrategyContractException(
                    "Unsupported PaymentInitiationException subtype",
                    exception);
        }
        if (!legal) {
            var failure = new PaymentChannelStrategyContractException(
                    "Initiation exception contradicts execution state", exception);
            LOGGER.error("event=payment.initiation.contract.failed provider={} operation={} transactionNo={} "
                    + "phase=FAILURE_CLASSIFICATION httpIoStarted={} responseVerified={} responseBound={} "
                    + "stack={}",
                    provider(), context.getOperation(), safeTransactionNo(context),
                    context.executionState.isHttpIoStarted(), context.executionState.isResponseVerified(),
                    context.executionState.isResponseBound(), PaymentErrorSanitizer.stackTrace(failure));
            throw failure;
        }
    }

    private void requireLegalQueryFailure(
            QueryContext context,
            PaymentQueryException exception) {
        if (exception instanceof PaymentOrderQueryRateLimitedException limited) {
            if (!context.executionState.isOrderQueryRateLimitDenied()
                    || !limited.getRetryAfter().equals(
                    context.executionState.getDeniedRetryAfter())) {
                throw new PaymentChannelStrategyContractException(
                        "Query exception contradicts execution state",
                        exception);
            }
            return;
        }
        if (!(exception instanceof PaymentQueryExecutionException)) {
            throw new PaymentChannelStrategyContractException(
                    "Unsupported PaymentQueryException subtype",
                    exception);
        }
    }

    private void requireHttpIoNotStarted(InitiationContext context) {
        if (context.executionState.isHttpIoStarted()) {
            throw new PaymentChannelStrategyContractException(
                    "Initiation HTTP I/O has already started");
        }
    }

    private void requireHttpIoStarted(InitiationContext context) {
        if (!context.executionState.isHttpIoStarted()) {
            throw new PaymentChannelStrategyContractException(
                    "Initiation HTTP I/O has not started");
        }
    }

    private void requireResponseVerifiedAndBound(InitiationContext context) {
        if (!context.executionState.isResponseVerified()
                || !context.executionState.isResponseBound()) {
            throw new PaymentChannelStrategyContractException(
                    "Initiation response is not verified and bound");
        }
    }

    private InitiationContext newInitiationContext(
            PaymentOperation operation,
            Object request) {
        InitiationContext context = new InitiationContext();
        context.setOperation(operation);
        context.setRequest(request);
        return context;
    }

    private QueryContext newCollectionOrderQueryContext(
            CollectionOrderQueryRequest request) {
        QueryContext context = new QueryContext();
        context.setRequest(request);
        context.executionState.queryType = "COLLECTION_ORDER";
        return context;
    }

    private QueryContext newTransferOrderQueryContext(
            TransferOrderQueryRequest request) {
        QueryContext context = new QueryContext();
        context.setRequest(request);
        context.executionState.queryType = "TRANSFER_ORDER";
        return context;
    }

    private QueryContext newMchBalanceQueryContext(
            MchBalanceQueryRequest request) {
        QueryContext context = new QueryContext();
        context.setRequest(request);
        context.executionState.queryType = "MCH_BALANCE";
        return context;
    }

    private CallbackContext minimumCallbackContext(
            PaymentOperation operation,
            Object operationContext) {
        CallbackContext context = new CallbackContext();
        context.setOperation(operation);
        context.setOperationContext(operationContext);
        return context;
    }

    private CollectionInitiationRequest collectionRequest(
            InitiationContext context) {
        return context.getRequest() instanceof CollectionInitiationRequest request
                ? request : null;
    }

    private TransferInitiationRequest transferRequest(
            InitiationContext context) {
        return context.getRequest() instanceof TransferInitiationRequest request
                ? request : null;
    }

    private CollectionOrderQueryRequest collectionQueryRequest(
            QueryContext context) {
        return context.getRequest() instanceof CollectionOrderQueryRequest request
                ? request : null;
    }

    private TransferOrderQueryRequest transferQueryRequest(
            QueryContext context) {
        return context.getRequest() instanceof TransferOrderQueryRequest request
                ? request : null;
    }

    private MchBalanceQueryRequest mchBalanceQueryRequest(
            QueryContext context) {
        return context.getRequest() instanceof MchBalanceQueryRequest request
                ? request : null;
    }

    private CollectionCallbackContext collectionCallbackContext(
            CallbackContext context) throws MchMd5ProtocolException {
        if (context.getOperationContext()
                instanceof CollectionCallbackContext operationContext) {
            return operationContext;
        }
        throw new MchMd5ProtocolException(
                "COLLECTION_CALLBACK_CONTEXT_INVALID");
    }

    private TransferCallbackContext transferCallbackContext(
            CallbackContext context) throws MchMd5ProtocolException {
        if (context.getOperationContext()
                instanceof TransferCallbackContext operationContext) {
            return operationContext;
        }
        throw new MchMd5ProtocolException(
                "TRANSFER_CALLBACK_CONTEXT_INVALID");
    }

    private String callbackSecret(CallbackContext context)
            throws MchMd5ProtocolException {
        if (context.getOperation() == PaymentOperation.COLLECTION) {
            CollectionCallbackContext operationContext =
                    collectionCallbackContext(context);
            if (operationContext.getConfig() == null) {
                throw new MchMd5ProtocolException(
                        "COLLECTION_CALLBACK_CONFIG_INVALID");
            }
            String secret = operationContext.getConfig().getSecret();
            if (StringUtils.isBlank(secret)) {
                throw new MchMd5ProtocolException(
                        "COLLECTION_CALLBACK_SECRET_MISSING");
            }
            return secret;
        }
        TransferCallbackContext operationContext =
                transferCallbackContext(context);
        if (operationContext.getConfig() == null) {
            throw new MchMd5ProtocolException(
                    "TRANSFER_CALLBACK_CONFIG_INVALID");
        }
        String secret = operationContext.getConfig().getSecret();
        if (StringUtils.isBlank(secret)) {
            throw new MchMd5ProtocolException(
                    "TRANSFER_CALLBACK_SECRET_MISSING");
        }
        return secret;
    }

    private Long callbackPaymentTransactionId(CallbackContext context) {
        Object operationContext = context.getOperationContext();
        if (operationContext instanceof CollectionCallbackContext collection) {
            return collection.getPaymentTransactionId();
        }
        if (operationContext instanceof TransferCallbackContext transfer) {
            return transfer.getPaymentTransactionId();
        }
        return null;
    }

    private String callbackTransactionNo(CallbackContext context) {
        Object operationContext = context.getOperationContext();
        if (operationContext instanceof CollectionCallbackContext collection) {
            return collection.getTransactionNo();
        }
        if (operationContext instanceof TransferCallbackContext transfer) {
            return transfer.getTransactionNo();
        }
        return null;
    }

    private String queryMchId(QueryContext context)
            throws MchMd5ProtocolException {
        Object request = context.getRequest();
        if (request instanceof CollectionOrderQueryRequest collection
                && collection.getConfig() != null) {
            return collection.getConfig().getMchId();
        }
        if (request instanceof TransferOrderQueryRequest transfer
                && transfer.getConfig() != null) {
            return transfer.getConfig().getMchId();
        }
        if (request instanceof MchBalanceQueryRequest balance
                && balance.getConfig() != null) {
            return balance.getConfig().getMchId();
        }
        throw new MchMd5ProtocolException("QUERY_MCH_ID_MISSING");
    }

    private String transactionNo(InitiationContext context) {
        if (context.getRequest() instanceof CollectionInitiationRequest request) {
            return request.getTransactionNo();
        }
        if (context.getRequest() instanceof TransferInitiationRequest request) {
            return request.getTransactionNo();
        }
        throw new PaymentChannelStrategyContractException(
                "Initiation Request type is invalid");
    }

    private String transactionNo(QueryContext context) {
        if (context.getRequest() instanceof CollectionOrderQueryRequest request) {
            return request.getTransactionNo();
        }
        if (context.getRequest() instanceof TransferOrderQueryRequest request) {
            return request.getTransactionNo();
        }
        throw new PaymentChannelStrategyContractException(
                "Order Query Request type is invalid");
    }

    private void requireCollectionQueryRequest(
            CollectionOrderQueryRequest request)
            throws MchMd5RequestValidationException {
        if (request == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 Collection Order Query request is missing");
        }
        requireQueryFacts(
                request.getConfig(),
                request.getAmount(),
                request.getInitiatedAt(),
                request.getTransactionNo(),
                "Collection Order Query");
    }

    private void requireTransferQueryRequest(
            TransferOrderQueryRequest request)
            throws MchMd5RequestValidationException {
        if (request == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 Transfer Order Query request is missing");
        }
        requireQueryFacts(
                request.getConfig(),
                request.getAmount(),
                request.getInitiatedAt(),
                request.getTransactionNo(),
                "Transfer Order Query");
    }

    private void requireQueryFacts(
            PaymentQueryConfig config,
            BigDecimal amount,
            Instant initiatedAt,
            String transactionNo,
            String operation) throws MchMd5RequestValidationException {
        if (config == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 " + operation + " config is missing");
        }
        if (amount == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 " + operation + " Amount is missing");
        }
        if (initiatedAt == null) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 " + operation + " Initiated At is missing");
        }
        if (StringUtils.isBlank(config.getMchId())) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 " + operation + " Merchant ID is missing");
        }
        if (StringUtils.isBlank(config.getSecret())) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 " + operation + " Secret is missing");
        }
        if (StringUtils.isBlank(transactionNo)) {
            throw new MchMd5RequestValidationException(
                    "MchMd5 " + operation
                            + " Payment Transaction Number is missing");
        }
    }

    private void requireSafeEndpoint(URI endpoint)
            throws MchMd5RequestValidationException {
        String scheme = endpoint == null ? null : endpoint.getScheme();
        String host = endpoint == null ? null : endpoint.getHost();
        boolean secure = "https".equalsIgnoreCase(scheme);
        boolean developmentLoopback = "http".equalsIgnoreCase(scheme)
                && isLoopbackHost(host);
        if (endpoint == null
                || !endpoint.isAbsolute()
                || (!secure && !developmentLoopback)
                || host == null
                || endpoint.getRawUserInfo() != null) {
            throw new MchMd5RequestValidationException(
                    "PAYMENT_ENDPOINT_INVALID");
        }
    }

    private boolean isLoopbackHost(String host) {
        return "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "[::1]".equals(host)
                || "::1".equals(host);
    }

    private String uriValue(URI uri)
            throws MchMd5RequestValidationException {
        String scheme = uri == null ? null : uri.getScheme();
        if (uri == null
                || !uri.isAbsolute()
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || !("http".equalsIgnoreCase(scheme)
                || "https".equalsIgnoreCase(scheme))) {
            throw new MchMd5RequestValidationException(
                    "PAYMENT_RETURN_URI_INVALID");
        }
        return uri.toString();
    }

    private String formatCollectionAmount(BigDecimal value)
            throws MchMd5RequestValidationException {
        if (value == null || value.signum() <= 0 || value.precision() - value.scale() > 17) {
            throw new MchMd5RequestValidationException(
                    "PAYMENT_AMOUNT_INVALID");
        }
        try {
            return DecimalUtils.toPlainString(value, 2);
        } catch (ArithmeticException exception) {
            throw new MchMd5RequestValidationException(
                    "PAYMENT_AMOUNT_PRECISION_INVALID", exception);
        }
    }

    /** 代付金额必须可无损规范化为整数元。 */
    private String formatTransferAmount(BigDecimal value)
            throws MchMd5RequestValidationException {
        if (!(value != null && value.signum() > 0 && DecimalUtils.hasAtMostDecimalPlaces(value, 0))) {
            throw new MchMd5RequestValidationException(
                    "PAYMENT_TRANSFER_AMOUNT_NOT_INTEGER");
        }
        return DecimalUtils.format(value, 0).toPlainString();
    }

    private String date(Instant value)
            throws MchMd5RequestValidationException {
        if (value == null) {
            throw new MchMd5RequestValidationException(
                    "PAYMENT_INITIATED_AT_MISSING");
        }
        return DATE_FORMATTER.format(value.atOffset(ZoneOffset.UTC));
    }

    private String requiredRespCode(Map<String, String> fields)
            throws MchMd5ProtocolException {
        return required(fields, "respCode");
    }

    private String required(Map<String, String> fields, String name)
            throws MchMd5ProtocolException {
        String value = fields == null ? null : fields.get(name);
        if (StringUtils.isBlank(value)) {
            throw new MchMd5ProtocolException(
                    "REQUIRED_PROVIDER_FIELD_MISSING_" + name);
        }
        return value;
    }

    private void requireEqual(
            Map<String, String> fields,
            String name,
            String expected) throws MchMd5ProtocolException {
        if (!Objects.equals(expected, required(fields, name))) {
            throw new MchMd5ProtocolException(
                    "PROVIDER_FIELD_MISMATCH_" + name);
        }
    }

    private void requireValue(
            String expected,
            String actual,
            String diagnostic) throws MchMd5ProtocolException {
        if (!Objects.equals(expected, actual)) {
            throw new MchMd5ProtocolException(diagnostic);
        }
    }

    private BigDecimal decimal(Map<String, String> fields, String name)
            throws MchMd5ProtocolException {
        try {
            return new BigDecimal(required(fields, name));
        } catch (NumberFormatException exception) {
            throw new MchMd5ProtocolException(
                    "PROVIDER_AMOUNT_INVALID_" + name, exception);
        }
    }

    private void requireAmount(
            Map<String, String> fields,
            String name,
            BigDecimal expected) throws MchMd5ProtocolException {
        if (expected == null) {
            throw new MchMd5ProtocolException(
                    "MchMd5 expected Amount is missing for Provider field "
                            + name);
        }
        if (decimal(fields, name).compareTo(expected) != 0) {
            throw new MchMd5ProtocolException(
                    "MchMd5 Provider Amount does not match expected Amount for field "
                            + name);
        }
    }

    private void requireInstant(
            Map<String, String> fields,
            String name,
            Instant expected) throws MchMd5ProtocolException {
        try {
            Instant actual = LocalDateTime.parse(
                            required(fields, name), DATE_FORMATTER)
                    .toInstant(ZoneOffset.UTC);
            if (!Objects.equals(actual, expected)) {
                throw new MchMd5ProtocolException(
                        "PROVIDER_DATE_MISMATCH_" + name);
            }
        } catch (DateTimeParseException exception) {
            throw new MchMd5ProtocolException(
                    "PROVIDER_DATE_INVALID_" + name, exception);
        }
    }

    private void requireProviderTransactionNo(
            String expected,
            String actual) throws MchMd5ProtocolException {
        if (expected != null && !expected.equals(actual)) {
            throw new MchMd5ProtocolException(
                    "PROVIDER_TRANSACTION_NUMBER_MISMATCH");
        }
    }

    private URI checkoutUrl(String value)
            throws MchMd5ProtocolException {
        try {
            URI uri = URI.create(value);
            if (!isSafeCheckoutUrl(uri)) {
                throw new MchMd5ProtocolException(
                        "CHECKOUT_URL_INVALID");
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            throw new MchMd5ProtocolException(
                    "CHECKOUT_URL_INVALID", exception);
        }
    }

    private boolean isSafeCheckoutUrl(URI uri) {
        return uri.isAbsolute()
                && "https".equalsIgnoreCase(uri.getScheme())
                && uri.getHost() != null
                && uri.getRawUserInfo() == null;
    }

    private PaymentSubTransactionOutcome transferOutcome(String value)
            throws MchMd5ProtocolException {
        return switch (value) {
            case "1" -> PaymentSubTransactionOutcome.SUCCEEDED;
            case "2" -> PaymentSubTransactionOutcome.FAILED;
            default -> throw new MchMd5ProtocolException(
                    "TRANSFER_CALLBACK_OUTCOME_INVALID");
        };
    }

    private void requireNonBlank(String value, String diagnostic)
            throws MchMd5RequestValidationException {
        if (StringUtils.isBlank(value)) {
            throw new MchMd5RequestValidationException(diagnostic);
        }
    }

    private String safe(String value, String fallback) {
        return PaymentErrorSanitizer.sanitize(value, fallback);
    }

    private void logInitiationFailure(
            InitiationContext context,
            String phase,
            long started,
            PaymentInitiationException exception) {
        String outcome = exception instanceof PaymentInitiationRejectedException ? "REJECTED"
                : exception instanceof PaymentInitiationNotSentException ? "NOT_SENT" : "UNCERTAIN";
        Map<String, String> fields = context.getResponseFields();
        LOGGER.warn("event=payment.initiation.failed provider={} operation={} transactionNo={} phase={} "
                + "outcome={} code={} providerCode={} tradeResult={} providerReason={} elapsedMs={} "
                + "stack={}",
                provider(), context.getOperation(), safeTransactionNo(context), phase, outcome,
                PaymentErrorSanitizer.reason(exception),
                safe(fields == null ? null : fields.get("respCode"), "missing"),
                safe(fields == null ? null : fields.get("tradeResult"), "missing"),
                exception instanceof PaymentInitiationRejectedException rejected
                        ? rejected.getSanitizedProviderReason()
                        : safe(fields == null ? null : fields.get(
                                context.getOperation() == PaymentOperation.TRANSFER ? "errorMsg" : "tradeMsg"), "none"),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started),
                PaymentErrorSanitizer.stackTrace(exception));
    }

    private String safeTransactionNo(InitiationContext context) {
        try {
            return PaymentErrorSanitizer.transactionNo(transactionNo(context));
        } catch (RuntimeException exception) {
            return "missing";
        }
    }

    private String queryReference(QueryContext context) {
        if (context.getRequest() instanceof CollectionOrderQueryRequest request) {
            return PaymentErrorSanitizer.transactionNo(request.getTransactionNo());
        }
        if (context.getRequest() instanceof TransferOrderQueryRequest request) {
            return PaymentErrorSanitizer.transactionNo(request.getTransactionNo());
        }
        return "MCH_BALANCE".equals(context.executionState.queryType) ? "notApplicable" : "missing";
    }

    private Long queryChannelId(QueryContext context) {
        return context.getRequest() instanceof MchBalanceQueryRequest request ? request.getPaymentChannelId() : null;
    }

    private void queryStep(QueryContext context, String phase) {
        context.executionState.phase = phase;
        LOGGER.debug("event=payment.query.step provider={} queryType={} transactionNo={} paymentChannelId={} phase={}",
                provider(), context.executionState.queryType, queryReference(context), queryChannelId(context), phase);
    }

    private void logQueryFailure(QueryContext context, Exception exception) {
        if (exception instanceof PaymentOrderQueryRateLimitedException
                || exception instanceof UnsupportedPaymentQueryException) {
            LOGGER.info("event=payment.query.stopped provider={} queryType={} transactionNo={} paymentChannelId={} "
                    + "queryResult={} retryAfterMs={}",
                    provider(), context.executionState.queryType, queryReference(context), queryChannelId(context),
                    exception instanceof UnsupportedPaymentQueryException ? "UNSUPPORTED" : "RATE_LIMITED",
                    exception instanceof PaymentOrderQueryRateLimitedException limited ? limited.getRetryAfter().toMillis() : null);
            return;
        }
        Throwable detail = exception.getCause() == null ? exception : exception.getCause();
        var logger = exception instanceof RuntimeException || detail instanceof PaymentProviderTransportException
                ? LOGGER.atError() : LOGGER.atWarn();
        logger.log("event=payment.query.failed provider={} queryType={} transactionNo={} paymentChannelId={} "
                + "phase={} reason={} elapsedMs={} stack={}",
                provider(), context.executionState.queryType, queryReference(context), queryChannelId(context),
                context.executionState.phase, PaymentErrorSanitizer.reason(detail),
                (System.nanoTime() - context.executionState.started) / 1_000_000,
                PaymentErrorSanitizer.stackTrace(exception));
    }

    @FunctionalInterface
    private interface QueryAssembler {
        void assemble(QueryContext context)
                throws MchMd5RequestValidationException;
    }

    /** 单次代收或代付发起的可变工作区，不持久化、不跨线程共享，字段按模板阶段逐步填充。 */
    @Getter
    @Setter
    @ToString(onlyExplicitlyIncluded = true)
    protected static class InitiationContext {
        /** 本次发起的代收或代付操作。 */
        private PaymentOperation operation;
        /** 对应操作的原始请求载体，在模板步骤中按操作类型读取。 */
        private Object request;
        /** 本次请求准备阶段选出的 Provider 发起地址。 */
        private URI endpoint;
        /** 本次请求签名或响应验签所需的敏感密钥。 */
        private String secret;
        /** 准备并签署的有序协议请求字段；字段是否就绪取决于当前步骤。 */
        private LinkedHashMap<String, String> requestFields;
        /** 编码后的完整请求正文，准备完成后用于审计和 HTTP 外呼。 */
        private String encodedRequest;
        /** 本次发起交换得到的完整 HTTP 响应，外呼完成前为空。 */
        private ProviderHttpResponse httpResponse;
        /** 解析后的协议响应字段，签名和业务绑定是否可信由后续步骤决定。 */
        private LinkedHashMap<String, String> responseFields;
        /** 最终代收或代付成功结果，只有通过完整后置校验后才对调用方返回。 */
        private Object result;
        /** 模板维护的内部执行证据，用于约束审计顺序和异常分类，扩展步骤不能直接替换。 */
        @Getter(AccessLevel.NONE)
        @Setter(AccessLevel.NONE)
        private final InitiationExecutionState executionState =
                new InitiationExecutionState();
        /** 扩展步骤是否已接管后续流程；为真仍必须满足成功结果和审计后置条件。 */
        private boolean handled;
    }

    /** 单次辅助查询的可变工作区，不保存查询历史或改写支付业务状态。 */
    @Getter
    @Setter
    @ToString(onlyExplicitlyIncluded = true)
    protected static class QueryContext {
        /** 本次代收订单、代付订单或商户余额查询请求。 */
        private Object request;
        /** 本次查询使用的当前通道查询地址。 */
        private URI endpoint;
        /** 本次查询签名和验签使用的当前查询密钥。 */
        private String secret;
        /** 准备并签署的有序协议请求字段；字段是否就绪取决于当前步骤。 */
        private LinkedHashMap<String, String> requestFields;
        /** 本次查询编码后的请求正文，不写入交易的发起审计字段。 */
        private String encodedRequest;
        /** 本次查询得到的 HTTP 响应，外呼完成前为空。 */
        private ProviderHttpResponse httpResponse;
        /** 解析后的协议响应字段，签名和业务绑定是否可信由后续步骤决定。 */
        private LinkedHashMap<String, String> responseFields;
        /** 经过协议校验及绑定的对应查询结果，不用于直接推进业务状态。 */
        private Object result;
        /** 模板维护的查询阶段、外呼和限频许可证据。 */
        @Getter(AccessLevel.NONE)
        @Setter(AccessLevel.NONE)
        private final QueryExecutionState executionState =
                new QueryExecutionState();
        /** 扩展步骤是否已接管后续查询；仍须满足结果完整性及订单查询限频契约。 */
        private boolean handled;
    }

    /** 单次回调处理的可变工作区，组合本地绑定事实、报文快照及唯一收尾计划。 */
    @Getter
    @Setter
    @ToString(onlyExplicitlyIncluded = true)
    protected static class CallbackContext {
        /** 本次回调对应的代收或代付操作。 */
        private PaymentOperation operation;
        /** 根据操作类型提供的本地代收或代付交易绑定事实。 */
        private Object operationContext;
        /** 用于读取验签字段与保存脱敏报文的本次回调请求快照。 */
        private ProviderCallbackRequestSnapshot requestSnapshot;
        /** 通过单值字段提取的协议字段；其可信性仍需验签与业务绑定校验。 */
        private LinkedHashMap<String, String> callbackFields;
        /** 本次回调最终的日志分类和子交易关联计划，处理完成后必须存在。 */
        private CallbackCompletion completion;
        /** 验签后扩展步骤是否已接管后续处理；接管方仍须给出有效收尾计划。 */
        private boolean handled;
    }

    /** MCH-MD5 回调内部的日志分类及子交易关联结果，随后交给统一 ACK 收尾。 */
    @Value
    protected static class CallbackCompletion {
        /** 本次回调的日志处理分类，用于选择对应 ACK 策略。 */
        ProviderCallbackLogResult logResult;
        /** 已经脱敏的稳定诊断文本。 */
        String sanitizedDiagnostic;
        /** 关联的权威支付子交易 ID；没有可关联结果时为 {@code null}。 */
        Long paymentSubTransactionId;

        protected CallbackCompletion(
                ProviderCallbackLogResult logResult,
                String sanitizedDiagnostic) {
            this(logResult, sanitizedDiagnostic, null);
        }

        protected CallbackCompletion(
                ProviderCallbackLogResult logResult,
                String sanitizedDiagnostic,
                Long paymentSubTransactionId) {
            this.logResult = logResult;
            this.sanitizedDiagnostic = sanitizedDiagnostic;
            this.paymentSubTransactionId = paymentSubTransactionId;
        }
    }

    /** 模板可确认的发起执行证据，用于检查成功审计条件及失败分类，避免扩展步骤任意声明结果。 */
    @Getter
    private static final class InitiationExecutionState {
        /** 模板是否已确认请求审计完成。 */
        private boolean requestRecorded;
        /** 模板是否已进入或不能排除已进入 Provider HTTP 交换阶段，用于排除不合法的未发送结论。 */
        private boolean httpIoStarted;
        /** 模板是否已确认响应原文审计完成。 */
        private boolean responseRecorded;
        /** 响应签名是否已通过验证。 */
        private boolean responseVerified;
        /** 响应业务字段是否已与本次交易绑定通过。 */
        private boolean responseBound;

        private void markRequestRecorded() {
            requestRecorded = true;
        }

        private void markHttpIoStarted() {
            httpIoStarted = true;
        }

        private void markResponseRecorded() {
            responseRecorded = true;
        }

        private void markResponseVerified() {
            responseVerified = true;
        }

        private void markResponseBound() {
            responseBound = true;
        }
    }

    /** 一次查询的阶段、耗时和限频执行证据，只存在于本次调用。 */
    @Getter
    private static final class QueryExecutionState {
        /** 本次查询类型，用于区分代收订单、代付订单和商户余额。 */
        private String queryType;
        /** 当前处理阶段的稳定诊断标识，初值为请求准备阶段。 */
        private String phase = "REQUEST_PREPARE";
        /** 调用开始时的单调纳秒计时值，仅用于计算耗时，不是 UTC 时间戳。 */
        private final long started = System.nanoTime();
        /** 本次查询是否已经进入 Provider HTTP 交换。 */
        private boolean httpIoStarted;
        /** 订单查询是否取得了共享限频许可；商户余额查询不使用该许可。 */
        private boolean orderQueryPermitAcquired;
        /** 本次订单查询是否被共享限频窗口拒绝。 */
        private boolean orderQueryRateLimitDenied;
        /** 限频拒绝时记录的正等待时长，用于核对抛出的重试时间；未被拒绝时为空。 */
        private java.time.Duration deniedRetryAfter;

        private void markHttpIoStarted() {
            httpIoStarted = true;
        }

        private void markOrderQueryPermitAcquired() {
            orderQueryPermitAcquired = true;
        }

        private void markOrderQueryRateLimitDenied(
                java.time.Duration retryAfter) {
            orderQueryRateLimitDenied = true;
            deniedRetryAfter = retryAfter;
        }
    }
}
