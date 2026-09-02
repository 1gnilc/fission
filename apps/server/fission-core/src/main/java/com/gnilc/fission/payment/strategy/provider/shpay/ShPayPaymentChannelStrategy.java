package com.gnilc.fission.payment.strategy.provider.shpay;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.gnilc.fission.payment.strategy.amount.ProviderAmountFormatter;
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
import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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

/** SHPay JSON protocol Adapter. */
@Component
public final class ShPayPaymentChannelStrategy implements PaymentChannelStrategy {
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
    private final PaymentSubTransactionApplication paymentSubTransactionApplication;
    private final ProviderCallbackExecutor callbackExecutor;
    private final Clock clock;

    public ShPayPaymentChannelStrategy(
            ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient,
            PaymentOrderQueryRateLimiter orderQueryRateLimiter,
            ShPaySigner signer,
            ObjectMapper objectMapper,
            PaymentSubTransactionApplication paymentSubTransactionApplication,
            ProviderCallbackExecutor callbackExecutor,
            Clock clock) {
        this.initiationExchange = initiationExchange;
        this.httpClient = httpClient;
        this.orderQueryRateLimiter = orderQueryRateLimiter;
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.paymentSubTransactionApplication = paymentSubTransactionApplication;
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
        if (request == null || request.getConfig() == null) {
            throw new PaymentInitiationNotSentException(
                    "SHPAY_COLLECTION_REQUEST_INVALID", null);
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
            body = initiationBody(
                    fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (ShPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException(
                    "SHPAY_COLLECTION_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(),
                request.getConfig().getEndpoint(),
                body);
        try {
            JsonNode result = successfulInitiationResult(response);
            requireText(result, "outTradeNo", request.getTransactionNo());
            return new CollectionInitiationResult(
                    secureUri(requiredText(result, "link")),
                    requiredText(result, "transNo"));
        } catch (PaymentInitiationException exception) {
            throw exception;
        } catch (ShPayProtocolException exception) {
            throw new PaymentInitiationUncertainException(
                    "SHPAY_COLLECTION_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public TransferInitiationResult initiateTransfer(
            TransferInitiationRequest request)
            throws PaymentInitiationException {
        if (request == null || request.getConfig() == null
                || request.getRecipient() == null) {
            throw new PaymentInitiationNotSentException(
                    "SHPAY_TRANSFER_REQUEST_INVALID", null);
        }
        String body;
        try {
            requireProviderEndpoint(request.getConfig().getEndpoint());
            if (!DecimalRules.isPositiveInteger(request.getAmount())) {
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
            body = initiationBody(
                    fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (ShPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException(
                    "SHPAY_TRANSFER_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(),
                request.getConfig().getEndpoint(),
                body);
        try {
            JsonNode result = successfulInitiationResult(response);
            requireText(result, "outTradeNo", request.getTransactionNo());
            return new TransferInitiationResult(requiredText(result, "transNo"));
        } catch (PaymentInitiationException exception) {
            throw exception;
        } catch (ShPayProtocolException exception) {
            throw new PaymentInitiationUncertainException(
                    "SHPAY_TRANSFER_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public CollectionOrderQueryResult queryCollectionOrder(
            CollectionOrderQueryRequest request) throws PaymentQueryException {
        try {
            JsonNode result = queryOrder(
                    request.getConfig(),
                    request.getTransactionNo(),
                    request.getProviderTransactionNo());
            CollectionOrderStatus status = switch (requiredText(
                    result, "transStatus")) {
                case "SUCCESS" -> CollectionOrderStatus.SUCCEEDED;
                case "PROCESSING" -> CollectionOrderStatus.UNPAID;
                case "FAIL", "REFUNDED" -> CollectionOrderStatus.FAILED;
                default -> throw new ShPayProtocolException(
                        "QUERY_STATUS_INVALID");
            };
            BigDecimal paidAmount = decimal(result, "transAmt", 4);
            return new CollectionOrderQueryResult(
                    status,
                    requiredText(result, "transNo"),
                    request.getAmount(),
                    paidAmount);
        } catch (ShPayProtocolException exception) {
            throw queryFailure("COLLECTION_QUERY_FAILED", exception);
        }
    }

    @Override
    public TransferOrderQueryResult queryTransferOrder(
            TransferOrderQueryRequest request) throws PaymentQueryException {
        try {
            JsonNode result = queryOrder(
                    request.getConfig(),
                    request.getTransactionNo(),
                    request.getProviderTransactionNo());
            TransferOrderStatus status = switch (requiredText(
                    result, "transStatus")) {
                case "SUCCESS" -> TransferOrderStatus.SUCCEEDED;
                case "PROCESSING" -> TransferOrderStatus.PROCESSING;
                case "FAIL" -> TransferOrderStatus.FAILED;
                default -> throw new ShPayProtocolException(
                        "QUERY_STATUS_INVALID");
            };
            BigDecimal amount = decimal(result, "transAmt", 6);
            if (!DecimalRules.isPositiveInteger(amount)) {
                throw new ShPayProtocolException(
                        "TRANSFER_QUERY_AMOUNT_NOT_INTEGER");
            }
            return new TransferOrderQueryResult(
                    status, requiredText(result, "transNo"), amount);
        } catch (ShPayProtocolException exception) {
            throw queryFailure("TRANSFER_QUERY_FAILED", exception);
        }
    }

    @Override
    public MchBalanceQueryResult queryMchBalance(
            MchBalanceQueryRequest request) throws PaymentQueryException {
        try {
            PaymentQueryConfig config = requireQueryConfig(request);
            LinkedHashMap<String, String> fields = queryIdentityFields(config);
            fields.put("sign", signer.sign(fields, config.getSecret()));
            JsonNode result = successfulResult(httpClient.get(
                    queryUri(config.getEndpoint(), fields)));
            requireText(result, "appId", config.getAppId());
            requireText(result, "currency", CURRENCY);
            return new MchBalanceQueryResult(
                    null, null, decimal(result, "availableAmt", 6));
        } catch (PaymentQueryException exception) {
            throw exception;
        } catch (PaymentProviderTransportException
                 | ShPayProtocolException exception) {
            throw queryFailure("BALANCE_QUERY_FAILED", exception);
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
        Map<String, String> fields = verifiedCallback(
                context == null ? null : context.getTransactionNo(),
                context == null ? null : context.getProviderTransactionNo(),
                context == null || context.getConfig() == null
                        ? null : context.getConfig().getSecret(),
                "PAYIN",
                request,
                snapshot);
        String status = required(fields, "transStatus");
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
        String paymentNo = required(fields, "reference");
        String initialAmount = fields.get("transAmt");
        String repeatAmount = fields.get("paymentAmount");
        boolean initial = initialAmount != null && !initialAmount.isEmpty();
        boolean repeat = repeatAmount != null && !repeatAmount.isEmpty();
        if (initial == repeat) {
            throw invalid("COLLECTION_PAYMENT_AMOUNT_FIELDS_INVALID", null);
        }
        PaymentSubTransactionResult result = paymentSubTransactionApplication.apply(
                new VerifiedPaymentSubTransaction(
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
                        null));
        return completion(result);
    }

    private ProviderCallbackExecutor.CallbackCompletion transferCompletion(
            TransferCallbackContext context,
            HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        Map<String, String> fields = verifiedCallback(
                context == null ? null : context.getTransactionNo(),
                context == null ? null : context.getProviderTransactionNo(),
                context == null || context.getConfig() == null
                        ? null : context.getConfig().getSecret(),
                "PAYOUT",
                request,
                snapshot);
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
        if (!DecimalRules.isPositiveInteger(amount)) {
            throw invalid("TRANSFER_CALLBACK_AMOUNT_NOT_INTEGER", null);
        }
        PaymentSubTransactionResult result = paymentSubTransactionApplication.apply(
                new VerifiedPaymentSubTransaction(
                        PaymentOperation.TRANSFER,
                        context.getTransactionNo(),
                        null,
                        outcome,
                        required(fields, "transNo"),
                        required(fields, "reference"),
                        amount,
                        PaymentCompletionSource.PROVIDER,
                        null,
                        null));
        return completion(result);
    }

    private Map<String, String> verifiedCallback(
            String transactionNo,
            String expectedProviderTransactionNo,
            String secret,
            String event,
            HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        try {
            if (request == null
                    || !"POST".equalsIgnoreCase(request.getMethod())
                    || request.getContentType() == null
                    || !request.getContentType().toLowerCase(java.util.Locale.ROOT)
                    .startsWith("application/json")
                    || transactionNo == null
                    || secret == null || secret.isBlank()) {
                throw new ShPayProtocolException("CALLBACK_CONTEXT_INVALID");
            }
            Map<String, String> fields = new LinkedHashMap<>(
                    snapshot.requireSingleValueFields());
            if (!signer.verify(
                    callbackSignedFields(fields),
                    secret,
                    required(fields, "sign"))) {
                throw new ShPayProtocolException("CALLBACK_SIGNATURE_INVALID");
            }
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
            return fields;
        } catch (ShPayProtocolException exception) {
            throw invalid("CALLBACK_PROTOCOL_INVALID", exception);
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
        long merchant = positiveLong(mchId, "MCHT_ID_INVALID");
        long application = positiveLong(appId, "APP_ID_INVALID");
        if (transactionNo == null || transactionNo.isBlank()
                || callbackUrl == null || !callbackUrl.isAbsolute()
                || amount == null || amount.signum() <= 0
                || description == null || description.isBlank()) {
            throw new ShPayProtocolException("INITIATION_REQUEST_INVALID");
        }
        LinkedHashMap<String, String> signed = new LinkedHashMap<>();
        signed.put("mchtId", Long.toString(merchant));
        signed.put("appId", Long.toString(application));
        signed.put("requestTime", DATE_FORMATTER.format(clock.instant()));
        signed.put("notifyUrl", callbackUrl.toString());
        signed.put("signType", SIGN_TYPE);
        signed.put("transAmt", ProviderAmountFormatter.trimmed(amount, 2));
        signed.put("outTradeNo", transactionNo);
        signed.put("subject", description);
        return signed;
    }

    private String initiationBody(
            LinkedHashMap<String, String> fields,
            String secret) throws ShPayProtocolException {
        if (secret == null || secret.isBlank()) {
            throw new ShPayProtocolException("INITIATION_SECRET_MISSING");
        }
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        fields.forEach(body::put);
        body.put("mchtId", positiveLong(fields.get("mchtId"), "MCHT_ID_INVALID"));
        body.put("appId", positiveLong(fields.get("appId"), "APP_ID_INVALID"));
        body.put("sign", signer.sign(fields, secret));
        try {
            return objectMapper.writeValueAsString(body);
        } catch (IOException exception) {
            throw new ShPayProtocolException(
                    "INITIATION_JSON_INVALID", exception);
        }
    }

    private JsonNode queryOrder(
            PaymentQueryConfig config,
            String transactionNo,
            String providerTransactionNo) throws PaymentQueryException,
            ShPayProtocolException {
        if (transactionNo == null || transactionNo.isBlank()) {
            throw new ShPayProtocolException("QUERY_TRANSACTION_MISSING");
        }
        QueryRateLimitDecision decision = orderQueryRateLimiter.acquire(
                transactionNo);
        if (decision == null) {
            throw new ShPayProtocolException("QUERY_RATE_LIMIT_RESULT_MISSING");
        }
        if (!decision.isAllowed()) {
            throw new PaymentOrderQueryRateLimitedException(
                    decision.getRemaining());
        }
        LinkedHashMap<String, String> fields = queryIdentityFields(config);
        fields.put("outTradeNo", transactionNo);
        fields.put("sign", signer.sign(fields, config.getSecret()));
        ProviderHttpResponse response;
        try {
            response = httpClient.get(queryUri(config.getEndpoint(), fields));
        } catch (PaymentProviderTransportException exception) {
            throw queryFailure("ORDER_QUERY_FAILED", exception);
        }
        JsonNode result = successfulResult(response);
        requireText(result, "outTradeNo", transactionNo);
        String actualProviderTransactionNo = requiredText(result, "transNo");
        if (providerTransactionNo != null
                && !providerTransactionNo.equals(actualProviderTransactionNo)) {
            throw new ShPayProtocolException(
                    "QUERY_PROVIDER_TRANSACTION_MISMATCH");
        }
        return result;
    }

    private LinkedHashMap<String, String> queryIdentityFields(
            PaymentQueryConfig config) throws ShPayProtocolException {
        if (config == null || config.getEndpoint() == null
                || config.getSecret() == null || config.getSecret().isBlank()) {
            throw new ShPayProtocolException("QUERY_CONFIG_INVALID");
        }
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mchtId", Long.toString(positiveLong(
                config.getMchId(), "MCHT_ID_INVALID")));
        fields.put("appId", Long.toString(positiveLong(
                config.getAppId(), "APP_ID_INVALID")));
        fields.put("requestTime", DATE_FORMATTER.format(clock.instant()));
        fields.put("signType", SIGN_TYPE);
        return fields;
    }

    private PaymentQueryConfig requireQueryConfig(MchBalanceQueryRequest request)
            throws PaymentQueryException {
        if (request == null || request.getConfig() == null) {
            throw queryFailure("BALANCE_QUERY_CONFIG_INVALID", null);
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

    private JsonNode successfulResult(ProviderHttpResponse response)
            throws ShPayProtocolException {
        JsonNode root = responseRoot(response);
        JsonNode success = requiredSuccessFlag(root);
        if (!success.booleanValue() || !root.path("result").isObject()) {
            throw new ShPayProtocolException("PROVIDER_RESPONSE_REJECTED");
        }
        return root.path("result");
    }

    private JsonNode successfulInitiationResult(ProviderHttpResponse response)
            throws ShPayProtocolException, PaymentInitiationRejectedException {
        JsonNode root = responseRoot(response);
        JsonNode success = requiredSuccessFlag(root);
        if (!success.booleanValue()) {
            JsonNode message = root.get("message");
            throw new PaymentInitiationRejectedException(
                    "PROVIDER_REJECTED",
                    message == null || message.isNull()
                            ? null : message.asText(),
                    null);
        }
        if (!root.path("result").isObject()) {
            throw new ShPayProtocolException("PROVIDER_RESPONSE_INVALID");
        }
        return root.path("result");
    }

    private JsonNode requiredSuccessFlag(JsonNode root)
            throws ShPayProtocolException {
        JsonNode success = root == null ? null : root.get("success");
        if (success == null || !success.isBoolean()) {
            throw new ShPayProtocolException("PROVIDER_RESPONSE_INVALID");
        }
        return success;
    }

    private JsonNode responseRoot(ProviderHttpResponse response)
            throws ShPayProtocolException {
        if (response == null || response.getBody() == null
                || response.getStatusCode() < 200
                || response.getStatusCode() >= 300) {
            throw new ShPayProtocolException("PROVIDER_RESPONSE_INVALID");
        }
        try {
            JsonNode root = objectMapper.readerFor(JsonNode.class)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .readTree(response.getBody());
            if (root == null || !root.isObject()) {
                throw new ShPayProtocolException("PROVIDER_RESPONSE_INVALID");
            }
            return root;
        } catch (IOException exception) {
            throw new ShPayProtocolException(
                    "PROVIDER_RESPONSE_INVALID", exception);
        }
    }

    private ProviderCallbackExecutor.CallbackCompletion completion(
            PaymentSubTransactionResult result) {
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
                    || Math.max(amount.stripTrailingZeros().scale(), 0) > 4) {
                throw new NumberFormatException("SHPay amount precision invalid");
            }
            return FinancialAmountRules.normalizeStorage(amount);
        } catch (IllegalArgumentException exception) {
            throw invalid("CALLBACK_AMOUNT_INVALID", exception);
        }
    }

    private BigDecimal decimal(JsonNode node, String name, int maximumScale)
            throws ShPayProtocolException {
        try {
            BigDecimal value = new BigDecimal(requiredText(node, name));
            if (value.signum() < 0
                    || Math.max(value.stripTrailingZeros().scale(), 0)
                    > maximumScale) {
                throw new NumberFormatException("Amount precision invalid");
            }
            return FinancialAmountRules.normalizeStorage(value);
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

    private static final class ShPayProtocolException extends Exception {
        private ShPayProtocolException(String message) {
            super(message);
        }

        private ShPayProtocolException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
