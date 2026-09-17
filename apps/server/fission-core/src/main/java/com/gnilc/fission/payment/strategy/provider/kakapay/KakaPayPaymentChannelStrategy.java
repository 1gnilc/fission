package com.gnilc.fission.payment.strategy.provider.kakapay;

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
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.amount.ProviderAmountFormatter;
import com.gnilc.fission.payment.strategy.callback.InvalidPaymentCallbackException;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackRequestSnapshot;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import com.gnilc.fission.utils.PhoneNumberRules;
import com.gnilc.fission.utils.AccountRandom;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** KakaPay NGN JSON protocol. Synchronous responses are authenticated by HTTPS. */
@Component
public final class KakaPayPaymentChannelStrategy implements PaymentChannelStrategy {
    private static final String CURRENCY = "NGN";

    private final ProviderInitiationExchange initiationExchange;
    private final PaymentProviderHttpClient httpClient;
    private final PaymentOrderQueryRateLimiter orderQueryRateLimiter;
    private final KakaPaySigner signer;
    private final ObjectMapper objectMapper;
    private final PaymentSubTransactionApplication subTransactions;
    private final ProviderCallbackExecutor callbackExecutor;

    public KakaPayPaymentChannelStrategy(
            ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient,
            PaymentOrderQueryRateLimiter orderQueryRateLimiter,
            KakaPaySigner signer,
            ObjectMapper objectMapper,
            PaymentSubTransactionApplication subTransactions,
            ProviderCallbackExecutor callbackExecutor) {
        this.initiationExchange = initiationExchange;
        this.httpClient = httpClient;
        this.orderQueryRateLimiter = orderQueryRateLimiter;
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.subTransactions = subTransactions;
        this.callbackExecutor = callbackExecutor;
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.KAKAPAY;
    }

    @Override
    public CollectionInitiationResult initiateCollection(CollectionInitiationRequest request)
            throws PaymentInitiationException {
        String body;
        try {
            require(request != null && request.getConfig() != null, "COLLECTION_CONFIG_MISSING");
            requireEndpoint(request.getConfig().getEndpoint());
            require(request.getConfig().getProviderChannelCode() != null
                    && !request.getConfig().getProviderChannelCode().isBlank(),
                    "COLLECTION_CHANNEL_INVALID");
            Map<String, String> fields = initiationFields(
                    request.getConfig().getMchId(), request.getTransactionNo(),
                    request.getAmount(), request.getCallbackUrl(), "payin.order.create");
            fields.put("customerName", AccountRandom.randomName());
            fields.put("customerEmail", AccountRandom.randomEmail());
            fields.put("customerPhone", AccountRandom.randomPhone());
            fields.put("payMethod", request.getConfig().getProviderChannelCode());
            if (request.getRedirectUrl() != null) {
                fields.put("redirectUrl", requireUrl(request.getRedirectUrl()));
            }
            body = signedBody(fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (KakaPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("KAKAPAY_COLLECTION_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(), request.getConfig().getEndpoint(), body);
        try {
            JsonNode root = initiationResult(response);
            requireEqual(root, "merchantId", request.getConfig().getMchId());
            requireEqual(root, "reference", request.getTransactionNo());
            requireAmount(decimal(root, "amount", 2), request.getAmount());
            URI checkoutUrl = URI.create(required(root, "payUrl"));
            requireUrl(checkoutUrl);
            return new CollectionInitiationResult(checkoutUrl, required(root, "transactionId"));
        } catch (KakaPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationUncertainException("KAKAPAY_COLLECTION_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public TransferInitiationResult initiateTransfer(TransferInitiationRequest request)
            throws PaymentInitiationException {
        String body;
        try {
            require(request != null, "TRANSFER_REQUEST_MISSING");
            requireEndpoint(request.getConfig().getEndpoint());
            require(DecimalRules.isPositiveInteger(request.getAmount()), "TRANSFER_AMOUNT_INVALID");
            Map<String, String> fields = initiationFields(
                    request.getConfig().getMchId(), request.getTransactionNo(),
                    request.getAmount(), request.getCallbackUrl(), "payout.order.create");
            fields.put("bankCode", request.getRecipient().getProviderBankCode());
            fields.put("name", request.getRecipient().getAccountHolder());
            fields.put("accountNumber", request.getRecipient().getAccountNumber());
            require(PhoneNumberRules.isValid(request.getRecipient().getDialCode(),
                    request.getRecipient().getPhone()), "TRANSFER_PHONE_INVALID");
            fields.put("phone", request.getRecipient().getDialCode() + request.getRecipient().getPhone());
            fields.put("email", AccountRandom.randomEmail());
            body = signedBody(fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (KakaPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("KAKAPAY_TRANSFER_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(), request.getConfig().getEndpoint(), body);
        try {
            return new TransferInitiationResult(required(initiationResult(response), "transactionId"));
        } catch (KakaPayProtocolException exception) {
            throw new PaymentInitiationUncertainException("KAKAPAY_TRANSFER_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public CollectionOrderQueryResult queryCollectionOrder(CollectionOrderQueryRequest request)
            throws PaymentQueryException {
        try {
            require(request != null, "COLLECTION_QUERY_MISSING");
            JsonNode root = queryOrder(request.getConfig(), request.getTransactionNo(), "payin.order.query");
            BigDecimal amount = decimal(root, "amount", 2);
            requireAmount(amount, request.getAmount());
            CollectionOrderStatus status = switch (required(root, "state")) {
                case "success" -> CollectionOrderStatus.SUCCEEDED;
                case "fail" -> CollectionOrderStatus.FAILED;
                case "waiting" -> CollectionOrderStatus.UNPAID;
                default -> throw new KakaPayProtocolException("COLLECTION_STATE_INVALID");
            };
            BigDecimal paidAmount = decimal(root, "realAmount", 2);
            require(status != CollectionOrderStatus.SUCCEEDED || paidAmount.signum() > 0,
                    "COLLECTION_PAID_AMOUNT_INVALID");
            // The published table omits transactionId, but the NGN gateway returns it.
            String transactionId = root.has("transactionId") ? required(root, "transactionId") : null;
            if (transactionId != null) {
                requireProviderTransactionNo(transactionId, request.getProviderTransactionNo());
            }
            return new CollectionOrderQueryResult(status, transactionId, amount, paidAmount);
        } catch (KakaPayProtocolException exception) {
            throw new PaymentQueryExecutionException("KAKAPAY_COLLECTION_QUERY_INVALID", exception);
        }
    }

    @Override
    public TransferOrderQueryResult queryTransferOrder(TransferOrderQueryRequest request)
            throws PaymentQueryException {
        try {
            require(request != null, "TRANSFER_QUERY_MISSING");
            JsonNode root = queryOrder(request.getConfig(), request.getTransactionNo(), "payout.order.query");
            requireEqual(root, "currency", CURRENCY);
            BigDecimal amount = decimal(root, "amount", 2);
            requireAmount(amount, request.getAmount());
            String transactionId = required(root, "transactionId");
            requireProviderTransactionNo(transactionId, request.getProviderTransactionNo());
            TransferOrderStatus status = switch (required(root, "state")) {
                case "success" -> TransferOrderStatus.SUCCEEDED;
                case "fail" -> TransferOrderStatus.FAILED;
                case "waiting" -> TransferOrderStatus.PROCESSING;
                default -> throw new KakaPayProtocolException("TRANSFER_STATE_INVALID");
            };
            BigDecimal paidAmount = decimal(root, "realAmount", 2);
            if (status == TransferOrderStatus.SUCCEEDED) {
                requireAmount(paidAmount, request.getAmount());
            }
            return new TransferOrderQueryResult(status, transactionId, amount);
        } catch (KakaPayProtocolException exception) {
            throw new PaymentQueryExecutionException("KAKAPAY_TRANSFER_QUERY_INVALID", exception);
        }
    }

    @Override
    public MchBalanceQueryResult queryMchBalance(MchBalanceQueryRequest request)
            throws PaymentQueryException {
        try {
            require(request != null, "BALANCE_QUERY_MISSING");
            JsonNode root = query(request.getConfig(), queryFields(request.getConfig(), "balance.query"));
            JsonNode currencies = root.get("currency");
            require(currencies != null && currencies.isObject(), "BALANCE_CURRENCY_INVALID");
            return new MchBalanceQueryResult(null, null,
                    decimal(currencies, CURRENCY, FinancialAmountRules.STORAGE_SCALE));
        } catch (KakaPayProtocolException exception) {
            throw new PaymentQueryExecutionException("KAKAPAY_BALANCE_QUERY_INVALID", exception);
        }
    }

    @Override
    public void handleCollectionCallback(CollectionCallbackContext context,
            HttpServletRequest request, HttpServletResponse response) {
        callbackExecutor.executePlanned(provider(), PaymentOperation.COLLECTION,
                context.getPaymentTransactionId(), context.getTransactionNo(), request, response,
                snapshot -> {
                    Map<String, String> fields = verifiedCallback(request, snapshot,
                            context.getConfig().getSecret(), context.getConfig().getMchId(),
                            context.getTransactionNo(), context.getProviderTransactionNo(), context.getAmount());
                    try {
                        require(required(fields, "payMethod").equals(context.getConfig().getProviderChannelCode()),
                                "CALLBACK_CHANNEL_MISMATCH");
                        String state = required(fields, "state");
                        BigDecimal paidAmount = amount(required(fields, "realAmount"), 2);
                        if ("waiting".equals(state) || "fail".equals(state)) {
                            return recorded(state);
                        }
                        require("success".equals(state), "COLLECTION_STATE_INVALID");
                        require(paidAmount.signum() > 0, "COLLECTION_PAID_AMOUNT_INVALID");
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.COLLECTION, context.getTransactionNo(),
                                PaymentSubTransactionType.INITIAL, PaymentSubTransactionOutcome.SUCCEEDED,
                                required(fields, "transactionId"), required(fields, "transactionId"),
                                paidAmount, PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (KakaPayProtocolException exception) {
                        throw invalid(exception);
                    }
                }, this::acknowledgement);
    }

    @Override
    public void handleTransferCallback(TransferCallbackContext context,
            HttpServletRequest request, HttpServletResponse response) {
        callbackExecutor.executePlanned(provider(), PaymentOperation.TRANSFER,
                context.getPaymentTransactionId(), context.getTransactionNo(), request, response,
                snapshot -> {
                    Map<String, String> fields = verifiedCallback(request, snapshot,
                            context.getConfig().getSecret(), context.getConfig().getMchId(),
                            context.getTransactionNo(), context.getProviderTransactionNo(), context.getAmount());
                    try {
                        require(CURRENCY.equals(required(fields, "currency")), "CALLBACK_CURRENCY_MISMATCH");
                        String state = required(fields, "state");
                        BigDecimal paidAmount = amount(required(fields, "realAmount"), 2);
                        if ("waiting".equals(state)) {
                            return recorded(state);
                        }
                        PaymentSubTransactionOutcome outcome = switch (state) {
                            case "success" -> PaymentSubTransactionOutcome.SUCCEEDED;
                            case "fail" -> PaymentSubTransactionOutcome.FAILED;
                            default -> throw new KakaPayProtocolException("TRANSFER_STATE_INVALID");
                        };
                        if (outcome == PaymentSubTransactionOutcome.SUCCEEDED) {
                            requireAmount(paidAmount, context.getAmount());
                        }
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.TRANSFER, context.getTransactionNo(), null, outcome,
                                required(fields, "transactionId"), required(fields, "transactionId"),
                                context.getAmount(), PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (KakaPayProtocolException exception) {
                        throw invalid(exception);
                    }
                }, this::acknowledgement);
    }

    private Map<String, String> verifiedCallback(HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot, String secret, String merchantId,
            String reference, String providerTransactionNo, BigDecimal expectedAmount)
            throws InvalidPaymentCallbackException {
        try {
            require("POST".equalsIgnoreCase(request.getMethod())
                    && request.getContentType() != null
                    && request.getContentType().toLowerCase(Locale.ROOT).startsWith("application/json"),
                    "CALLBACK_TRANSPORT_INVALID");
            Map<String, String> fields = new LinkedHashMap<>(snapshot.requireSingleValueFields());
            String signature = required(fields, "sign");
            // The documented failReason is diagnostic and explicitly unsigned.
            fields.remove("failReason");
            require(signer.verify(fields, secret, signature), "CALLBACK_SIGNATURE_INVALID");
            require(merchantId.equals(required(fields, "merchantId")), "CALLBACK_MERCHANT_MISMATCH");
            require(reference.equals(required(fields, "reference")), "CALLBACK_REFERENCE_MISMATCH");
            requireProviderTransactionNo(required(fields, "transactionId"), providerTransactionNo);
            requireAmount(amount(required(fields, "amount"), 2), expectedAmount);
            return fields;
        } catch (KakaPayProtocolException | IllegalArgumentException exception) {
            throw new InvalidPaymentCallbackException("KAKAPAY_CALLBACK_INVALID", exception);
        }
    }

    private Map<String, String> initiationFields(String merchantId, String reference,
            BigDecimal amount, URI callbackUrl, String eventType) throws KakaPayProtocolException {
        require(merchantId != null && !merchantId.isBlank(), "MERCHANT_MISSING");
        requireReference(reference);
        require(amount != null && amount.signum() > 0, "AMOUNT_INVALID");
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchantId", merchantId);
        fields.put("eventType", eventType);
        fields.put("reference", reference);
        fields.put("amount", ProviderAmountFormatter.fixed(amount, 2));
        fields.put("currency", CURRENCY);
        fields.put("notifyUrl", requireUrl(callbackUrl));
        return fields;
    }

    private String signedBody(Map<String, String> fields, String secret) throws KakaPayProtocolException {
        try {
            fields.put("sign", signer.sign(fields, secret));
            return objectMapper.writeValueAsString(fields);
        } catch (IOException | IllegalArgumentException exception) {
            throw new KakaPayProtocolException("REQUEST_SERIALIZATION_INVALID", exception);
        }
    }

    private JsonNode queryOrder(PaymentQueryConfig config, String reference, String eventType)
            throws KakaPayProtocolException, PaymentQueryException {
        Map<String, String> fields = queryFields(config, eventType);
        requireReference(reference);
        fields.put("reference", reference);
        QueryRateLimitDecision decision = orderQueryRateLimiter.acquire(reference);
        require(decision != null, "QUERY_RATE_LIMIT_RESULT_MISSING");
        if (!decision.isAllowed()) {
            throw new PaymentOrderQueryRateLimitedException(decision.getRemaining());
        }
        JsonNode root = query(config, fields);
        requireEqual(root, "reference", reference);
        return root;
    }

    private Map<String, String> queryFields(PaymentQueryConfig config, String eventType)
            throws KakaPayProtocolException, UnsupportedPaymentQueryException {
        if (config == null) {
            throw new UnsupportedPaymentQueryException();
        }
        requireEndpoint(config.getEndpoint());
        require(config.getMchId() != null && !config.getMchId().isBlank(), "QUERY_MERCHANT_MISSING");
        require(config.getSecret() != null && !config.getSecret().isBlank(), "QUERY_SECRET_MISSING");
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchantId", config.getMchId());
        fields.put("eventType", eventType);
        return fields;
    }

    private JsonNode query(PaymentQueryConfig config, Map<String, String> fields)
            throws KakaPayProtocolException, PaymentQueryExecutionException {
        try {
            JsonNode root = responseRoot(httpClient.postJson(config.getEndpoint(), signedBody(fields, config.getSecret())));
            requireEqual(root, "statusCode", "success");
            requireEqual(root, "merchantId", config.getMchId());
            return root;
        } catch (PaymentProviderTransportException exception) {
            throw new PaymentQueryExecutionException("KAKAPAY_QUERY_TRANSPORT_FAILURE", exception);
        }
    }

    private JsonNode initiationResult(ProviderHttpResponse response)
            throws KakaPayProtocolException, PaymentInitiationRejectedException {
        JsonNode root = responseRoot(response);
        if ("fail".equals(required(root, "statusCode"))) {
            throw new PaymentInitiationRejectedException("KAKAPAY_PROVIDER_REJECTED",
                    required(root, "statusMessage"), null);
        }
        requireEqual(root, "statusCode", "success");
        return root;
    }

    private JsonNode responseRoot(ProviderHttpResponse response) throws KakaPayProtocolException {
        require(response != null && response.getBody() != null
                && response.getStatusCode() >= 200 && response.getStatusCode() < 300,
                "HTTP_RESPONSE_INVALID");
        try {
            JsonNode root = objectMapper.readerFor(JsonNode.class)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION).readTree(response.getBody());
            require(root != null && root.isObject(), "RESPONSE_JSON_INVALID");
            return root;
        } catch (IOException exception) {
            throw new KakaPayProtocolException("RESPONSE_JSON_INVALID", exception);
        }
    }

    private String required(JsonNode node, String name) throws KakaPayProtocolException {
        JsonNode value = node == null ? null : node.get(name);
        require(value != null && value.isTextual() && !value.textValue().isBlank(), "FIELD_INVALID_" + name);
        return value.textValue();
    }

    private String required(Map<String, String> fields, String name) throws KakaPayProtocolException {
        String value = fields.get(name);
        require(value != null && !value.isBlank(), "FIELD_INVALID_" + name);
        return value;
    }

    private void requireEqual(JsonNode node, String name, String expected) throws KakaPayProtocolException {
        require(required(node, name).equals(expected), "FIELD_MISMATCH_" + name);
    }

    private BigDecimal decimal(JsonNode node, String name, int scale) throws KakaPayProtocolException {
        return amount(required(node, name), scale);
    }

    private BigDecimal amount(String value, int maximumScale) throws KakaPayProtocolException {
        try {
            require(value.matches("[0-9]+(?:\\.[0-9]+)?"), "AMOUNT_INVALID");
            BigDecimal result = new BigDecimal(value);
            require(result.stripTrailingZeros().scale() <= maximumScale, "AMOUNT_PRECISION_INVALID");
            return FinancialAmountRules.normalizeStorage(result);
        } catch (IllegalArgumentException exception) {
            throw new KakaPayProtocolException("AMOUNT_INVALID", exception);
        }
    }

    private void requireAmount(BigDecimal actual, BigDecimal expected) throws KakaPayProtocolException {
        require(expected != null && actual.compareTo(expected) == 0, "AMOUNT_MISMATCH");
    }

    private void requireProviderTransactionNo(String actual, String expected) throws KakaPayProtocolException {
        require(expected == null || expected.equals(actual), "PROVIDER_TRANSACTION_MISMATCH");
    }

    private void requireReference(String reference) throws KakaPayProtocolException {
        require(reference != null && !reference.isBlank() && !reference.contains("_"), "REFERENCE_INVALID");
    }

    private void requireEndpoint(URI endpoint) throws KakaPayProtocolException {
        requireUrl(endpoint);
        require("https".equalsIgnoreCase(endpoint.getScheme())
                && endpoint.getRawFragment() == null, "ENDPOINT_INVALID");
    }

    private String requireUrl(URI uri) throws KakaPayProtocolException {
        require(uri != null && uri.isAbsolute() && uri.getHost() != null
                && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                && uri.getRawUserInfo() == null, "URL_INVALID");
        return uri.toString();
    }

    private void require(boolean valid, String diagnostic) throws KakaPayProtocolException {
        if (!valid) {
            throw new KakaPayProtocolException(diagnostic);
        }
    }

    private InvalidPaymentCallbackException invalid(KakaPayProtocolException exception) {
        return new InvalidPaymentCallbackException(exception.getMessage(), exception);
    }

    private ProviderCallbackExecutor.CallbackCompletion recorded(String state) {
        return new ProviderCallbackExecutor.CallbackCompletion(ProviderCallbackLogResult.RECORDED, state);
    }

    private ProviderCallbackExecutor.CallbackCompletion completion(PaymentSubTransactionResult result) {
        return switch (result.getStatus()) {
            case APPLIED -> new ProviderCallbackExecutor.CallbackCompletion(
                    ProviderCallbackLogResult.APPLIED, "APPLIED", result.getSubTransactionId());
            case DUPLICATE -> new ProviderCallbackExecutor.CallbackCompletion(
                    ProviderCallbackLogResult.DUPLICATE, "DUPLICATE", result.getSubTransactionId());
            case CONFLICT -> new ProviderCallbackExecutor.CallbackCompletion(
                    ProviderCallbackLogResult.CONFLICT, "CONFLICT", result.getSubTransactionId());
        };
    }

    private ProviderCallbackExecutor.Acknowledgement acknowledgement(ProviderCallbackLogResult result) {
        return switch (result) {
            case APPLIED, DUPLICATE, RECORDED -> new ProviderCallbackExecutor.Acknowledgement(200, "ok");
            case INVALID -> new ProviderCallbackExecutor.Acknowledgement(400, "fail");
            case CONFLICT -> new ProviderCallbackExecutor.Acknowledgement(409, "fail");
            case PROCESSING_FAILED -> new ProviderCallbackExecutor.Acknowledgement(500, "fail");
        };
    }

    private static final class KakaPayProtocolException extends Exception {
        private KakaPayProtocolException(String message) {
            super(message);
        }

        private KakaPayProtocolException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
