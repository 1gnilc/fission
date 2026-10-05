package com.gnilc.fission.payment.strategy.provider.allpay;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationFeature;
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
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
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
import com.gnilc.fission.utils.AccountRandom;
import com.gnilc.fission.utils.FinancialAmountRules;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/** Allpay NGN protocol; synchronous responses are authenticated by HTTPS. */
@Component
public final class AllpayPaymentChannelStrategy implements PaymentChannelStrategy {
    private final ProviderInitiationExchange initiationExchange;
    private final PaymentProviderHttpClient httpClient;
    private final PaymentOrderQueryRateLimiter rateLimiter;
    private final AllpaySigner signer;
    private final ObjectMapper objectMapper;
    private final PaymentSubTransactionApplication subTransactions;
    private final ProviderCallbackExecutor callbackExecutor;
    private final Clock clock;

    public AllpayPaymentChannelStrategy(ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient, PaymentOrderQueryRateLimiter rateLimiter,
            AllpaySigner signer, ObjectMapper objectMapper,
            PaymentSubTransactionApplication subTransactions,
            ProviderCallbackExecutor callbackExecutor, Clock clock) {
        this.initiationExchange = initiationExchange;
        this.httpClient = httpClient;
        this.rateLimiter = rateLimiter;
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.subTransactions = subTransactions;
        this.callbackExecutor = callbackExecutor;
        this.clock = clock;
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.ALLPAY;
    }

    @Override
    public CollectionInitiationResult initiateCollection(CollectionInitiationRequest request)
            throws PaymentInitiationException {
        String body;
        try {
            require(request != null && request.getConfig() != null, "COLLECTION_CONFIG_MISSING");
            requireEndpoint(request.getConfig().getEndpoint());
            Map<String, String> fields = initiationFields(request.getConfig().getMchId(),
                    request.getTransactionNo(),
                    request.getAmount(), request.getCallbackUrl());
            fields.put("customerName", AccountRandom.randomName());
            fields.put("returnUrl", requireUrl(request.getRedirectUrl()));
            body = signedBody(fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (AllpayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("ALLPAY_COLLECTION_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(), request.getConfig().getEndpoint(), body, Map.of("account", request.getConfig().getMchId()));
        try {
            Map<String, String> fields = initiationResult(response);
            URI checkout = checkoutUrl(required(fields, "url"));
            return new CollectionInitiationResult(checkout, required(fields, "transactionId"));
        } catch (AllpayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationUncertainException("ALLPAY_COLLECTION_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public TransferInitiationResult initiateTransfer(TransferInitiationRequest request)
            throws PaymentInitiationException {
        String body;
        try {
            require(request != null, "TRANSFER_REQUEST_MISSING");
            requireEndpoint(request.getConfig().getEndpoint());
            Map<String, String> fields = initiationFields(request.getConfig().getMchId(),
                    request.getTransactionNo(),
                    request.getAmount(), request.getCallbackUrl());
            require(request.getAmount().compareTo(new BigDecimal("100")) >= 0, "TRANSFER_AMOUNT_TOO_SMALL");
            require(request.getRecipient().getAccountNumber().matches("[0-9]{10}"), "ACCOUNT_NUMBER_INVALID");
            require(request.getDescription().matches("[A-Za-z0-9 ]{1,40}"), "NARRATION_INVALID");
            fields.put("accountName", request.getRecipient().getAccountHolder());
            fields.put("accountNo", request.getRecipient().getAccountNumber());
            fields.put("bankCode", request.getRecipient().getProviderBankCode());
            fields.put("narration", request.getDescription());
            body = signedBody(fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (AllpayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("ALLPAY_TRANSFER_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(), request.getConfig().getEndpoint(), body, Map.of("account", request.getConfig().getMchId()));
        try {
            Map<String, String> fields = initiationResult(response);
            requireEqual(fields, "status", "0");
            return new TransferInitiationResult(required(fields, "transactionId"));
        } catch (AllpayProtocolException exception) {
            throw new PaymentInitiationUncertainException("ALLPAY_TRANSFER_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public CollectionOrderQueryResult queryCollectionOrder(CollectionOrderQueryRequest request)
            throws PaymentQueryException {
        try {
            Map<String, String> fields = queryOrder(request.getConfig(), request.getTransactionNo(),
                    request.getProviderTransactionNo());
            CollectionOrderStatus status = switch (required(fields, "status")) {
                case "1" -> CollectionOrderStatus.SUCCEEDED;
                case "0", "3" -> CollectionOrderStatus.UNPAID;
                case "2" -> CollectionOrderStatus.FAILED;
                default -> throw new AllpayProtocolException("COLLECTION_STATUS_INVALID");
            };
            BigDecimal requestedAmount = amount(required(fields, "amount"), FinancialAmountRules.STORAGE_SCALE);
            requireAmount(requestedAmount, request.getAmount());
            BigDecimal paidAmount = amount(required(fields, "actualAmount"), FinancialAmountRules.STORAGE_SCALE);
            require(status != CollectionOrderStatus.SUCCEEDED || paidAmount.signum() > 0, "COLLECTION_PAID_AMOUNT_INVALID");
            return new CollectionOrderQueryResult(status, required(fields, "transactionId"), requestedAmount, paidAmount);
        } catch (AllpayProtocolException exception) {
            throw new PaymentQueryExecutionException("ALLPAY_COLLECTION_QUERY_INVALID: " + exception.getMessage(), exception);
        }
    }

    @Override
    public TransferOrderQueryResult queryTransferOrder(TransferOrderQueryRequest request)
            throws PaymentQueryException {
        try {
            Map<String, String> fields = queryOrder(request.getConfig(), request.getTransactionNo(),
                    request.getProviderTransactionNo());
            BigDecimal amount = amount(required(fields, "amount"), 2);
            requireAmount(amount, request.getAmount());
            TransferOrderStatus status = switch (required(fields, "status")) {
                case "1" -> TransferOrderStatus.SUCCEEDED;
                case "0", "3" -> TransferOrderStatus.PROCESSING;
                case "2" -> TransferOrderStatus.FAILED;
                default -> throw new AllpayProtocolException("TRANSFER_STATUS_INVALID");
            };
            return new TransferOrderQueryResult(status, required(fields, "transactionId"), amount);
        } catch (AllpayProtocolException exception) {
            throw new PaymentQueryExecutionException("ALLPAY_TRANSFER_QUERY_INVALID: " + exception.getMessage(), exception);
        }
    }

    @Override
    public MchBalanceQueryResult queryMchBalance(MchBalanceQueryRequest request) throws PaymentQueryException {
        try {
            PaymentQueryConfig config = request.getConfig();
            Map<String, String> fields = query(config, queryFields(config));
            requireEqual(fields, "account", config.getMchId());
            return new MchBalanceQueryResult(null, null,
                    amount(required(fields, "balance"), FinancialAmountRules.STORAGE_SCALE));
        } catch (AllpayProtocolException exception) {
            throw new PaymentQueryExecutionException("ALLPAY_BALANCE_QUERY_INVALID: " + exception.getMessage(), exception);
        }
    }

    @Override
    public void handleCollectionCallback(CollectionCallbackContext context,
            HttpServletRequest request, HttpServletResponse response) {
        callbackExecutor.executePlanned(provider(), PaymentOperation.COLLECTION,
                context.getPaymentTransactionId(), context.getTransactionNo(), request, response,
                snapshot -> {
                    try {
                        Map<String, String> fields = verifiedCallback(request, snapshot,
                                context.getConfig().getSecret(), context.getConfig().getMchId(),
                                context.getTransactionNo(), context.getProviderTransactionNo());
                        String status = required(fields, "status");
                        BigDecimal paidAmount = amount(required(fields, "amount"), FinancialAmountRules.STORAGE_SCALE);
                        if ("2".equals(status)) {
                            return recorded(status);
                        }
                        require("1".equals(status), "COLLECTION_STATUS_INVALID");
                        require(paidAmount.signum() > 0, "COLLECTION_PAID_AMOUNT_INVALID");
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.COLLECTION, context.getTransactionNo(),
                                PaymentSubTransactionType.INITIAL, PaymentSubTransactionOutcome.SUCCEEDED,
                                required(fields, "transactionId"), required(fields, "transactionId"),
                                paidAmount, PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (AllpayProtocolException exception) {
                        throw new InvalidPaymentCallbackException("ALLPAY_CALLBACK_INVALID", exception);
                    }
                }, this::acknowledgement);
    }

    @Override
    public void handleTransferCallback(TransferCallbackContext context,
            HttpServletRequest request, HttpServletResponse response) {
        callbackExecutor.executePlanned(provider(), PaymentOperation.TRANSFER,
                context.getPaymentTransactionId(), context.getTransactionNo(), request, response,
                snapshot -> {
                    try {
                        Map<String, String> fields = verifiedCallback(request, snapshot,
                                context.getConfig().getSecret(), context.getConfig().getMchId(),
                                context.getTransactionNo(), context.getProviderTransactionNo());
                        requireAmount(amount(required(fields, "amount"), 2), context.getAmount());
                        String status = required(fields, "status");
                        PaymentSubTransactionOutcome outcome = switch (status) {
                            case "1" -> PaymentSubTransactionOutcome.SUCCEEDED;
                            case "2" -> PaymentSubTransactionOutcome.FAILED;
                            default -> throw new AllpayProtocolException("TRANSFER_STATUS_INVALID");
                        };
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.TRANSFER, context.getTransactionNo(), null, outcome,
                                required(fields, "transactionId"), required(fields, "transactionId"),
                                context.getAmount(), PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (AllpayProtocolException exception) {
                        throw new InvalidPaymentCallbackException("ALLPAY_CALLBACK_INVALID", exception);
                    }
                }, this::acknowledgement);
    }

    private Map<String, String> verifiedCallback(HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot, String secret, String merchantNo,
            String reference, String providerReference) throws InvalidPaymentCallbackException, AllpayProtocolException {
        require("POST".equalsIgnoreCase(request.getMethod())
                && request.getContentType() != null
                && request.getContentType().split(";", 2)[0].strip().equalsIgnoreCase("application/json"),
                "CALLBACK_TRANSPORT_INVALID");
        Map<String, String> fields = callbackFields(snapshot.requireRawBody());
        require(signer.verify(fields, secret, required(fields, "sign")), "CALLBACK_SIGNATURE_INVALID");
        requireEqual(fields, "account", merchantNo);
        requireEqual(fields, "orderId", reference);
        requireProviderReference(fields, providerReference);
        return fields;
    }

    private Map<String, String> initiationFields(String merchantNo,
            String reference, BigDecimal amount, URI callback) throws AllpayProtocolException {
        require(reference != null && !reference.isBlank() && reference.length() <= 50, "REFERENCE_INVALID");
        require(amount != null && amount.signum() > 0, "AMOUNT_INVALID");
        Map<String, String> fields = commonFields(merchantNo);
        fields.put("orderId", reference);
        fields.put("amount", ProviderAmountFormatter.fixed(amount, 2));
        fields.put("notifyUrl", requireUrl(callback));
        return fields;
    }

    private Map<String, String> commonFields(String merchantNo) throws AllpayProtocolException {
        require(merchantNo != null && !merchantNo.isBlank(), "MERCHANT_MISSING");
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("timestamp", Long.toString(clock.millis()));
        return fields;
    }

    private String signedBody(Map<String, String> fields, String secret) throws AllpayProtocolException {
        try {
            fields.put("sign", signer.sign(fields, secret));
            Map<String, Object> body = new LinkedHashMap<>(fields);
            body.put("timestamp", Long.parseLong(fields.get("timestamp")));
            return objectMapper.writeValueAsString(body);
        } catch (IOException | IllegalArgumentException exception) {
            throw new AllpayProtocolException("REQUEST_SERIALIZATION_INVALID", exception);
        }
    }

    private Map<String, String> queryFields(PaymentQueryConfig config)
            throws AllpayProtocolException, UnsupportedPaymentQueryException {
        if (config == null) {
            throw new UnsupportedPaymentQueryException();
        }
        requireEndpoint(config.getEndpoint());
        require(config.getSecret() != null && !config.getSecret().isBlank(), "QUERY_SECRET_MISSING");
        return commonFields(config.getMchId());
    }

    private Map<String, String> queryOrder(PaymentQueryConfig config, String reference, String providerReference)
            throws AllpayProtocolException, PaymentQueryException {
        Map<String, String> fields = queryFields(config);
        require(reference != null && !reference.isBlank(), "REFERENCE_MISSING");
        fields.put("merchantRef", reference);
        QueryRateLimitDecision decision = rateLimiter.acquire(reference);
        require(decision != null, "QUERY_RATE_LIMIT_RESULT_MISSING");
        if (!decision.isAllowed()) {
            throw new PaymentOrderQueryRateLimitedException(decision.getRemaining());
        }
        Map<String, String> result = query(config, fields);
        requireEqual(result, "orderId", reference);
        requireProviderReference(result, providerReference);
        return result;
    }

    private Map<String, String> query(PaymentQueryConfig config, Map<String, String> fields)
            throws AllpayProtocolException, PaymentQueryExecutionException {
        try {
            JsonNode root = responseJson(httpClient.postJson(
                    config.getEndpoint(), signedBody(fields, config.getSecret()), Map.of("account", config.getMchId())));
            require("0".equals(root.path("code").asText()), "QUERY_REJECTED");
            return dataFields(root);
        } catch (PaymentProviderTransportException exception) {
            throw new PaymentQueryExecutionException("ALLPAY_QUERY_TRANSPORT_FAILURE", exception);
        }
    }

    private Map<String, String> initiationResult(ProviderHttpResponse response)
            throws AllpayProtocolException, PaymentInitiationRejectedException {
        JsonNode root = responseJson(response);
        String code = root.path("code").asText();
        // Duplicate orders and server errors do not establish that no transfer was accepted.
        if (java.util.Set.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "13", "14", "15").contains(code)) {
            throw new PaymentInitiationRejectedException("ALLPAY_REJECTED_" + code, "ALLPAY_CODE_" + code, null);
        }
        require("0".equals(code), "INITIATION_RESULT_UNCERTAIN");
        return dataFields(root);
    }

    private JsonNode responseJson(ProviderHttpResponse response) throws AllpayProtocolException {
        require(response != null && response.getStatusCode() >= 200 && response.getStatusCode() < 300
                && response.getBody() != null, "HTTP_RESPONSE_INVALID");
        try {
            JsonNode root = objectMapper.readerFor(JsonNode.class)
                    .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION).readTree(response.getBody());
            require(root != null && root.isObject(), "RESPONSE_JSON_INVALID");
            return root;
        } catch (IOException exception) {
            throw new AllpayProtocolException("RESPONSE_JSON_INVALID", exception);
        }
    }

    private Map<String, String> dataFields(JsonNode root) throws AllpayProtocolException {
        JsonNode data = root.path("data");
        require(data.isObject(), "RESPONSE_DATA_INVALID");
        Map<String, String> fields = new LinkedHashMap<>();
        data.fields().forEachRemaining(entry -> {
            if (entry.getValue().isTextual() || entry.getValue().isNumber()) {
                fields.put(entry.getKey(), entry.getValue().asText());
            }
        });
        return fields;
    }

    private Map<String, String> callbackFields(byte[] body) throws AllpayProtocolException {
        // Preserve the provider's decimal spelling: parsing through double changes signed values.
        try (JsonParser parser = objectMapper.getFactory().createParser(body)) {
            parser.enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
            require(parser.nextToken() == JsonToken.START_OBJECT, "CALLBACK_JSON_INVALID");
            Map<String, String> fields = new LinkedHashMap<>();
            while (parser.nextToken() != JsonToken.END_OBJECT) {
                require(parser.currentToken() == JsonToken.FIELD_NAME, "CALLBACK_JSON_INVALID");
                String name = parser.currentName();
                JsonToken token = parser.nextToken();
                require(token != null && token.isScalarValue(), "CALLBACK_FIELD_INVALID");
                fields.put(name, token == JsonToken.VALUE_NULL ? null : parser.getText());
            }
            require(parser.nextToken() == null, "CALLBACK_JSON_INVALID");
            return fields;
        } catch (IOException exception) {
            throw new AllpayProtocolException("CALLBACK_JSON_INVALID", exception);
        }
    }

    private String required(Map<String, String> fields, String name) throws AllpayProtocolException {
        String value = fields.get(name);
        require(value != null && !value.isBlank(), "FIELD_INVALID_" + name);
        return value;
    }

    private void requireEqual(Map<String, String> fields, String name, String expected) throws AllpayProtocolException {
        require(required(fields, name).equals(expected), "FIELD_MISMATCH_" + name);
    }

    private void requireProviderReference(Map<String, String> fields, String expected) throws AllpayProtocolException {
        String actual = required(fields, "transactionId");
        require(expected == null || actual.equals(expected), "PROVIDER_TRANSACTION_MISMATCH");
    }

    private BigDecimal amount(String value, int maximumScale) throws AllpayProtocolException {
        try {
            require(value.matches("[0-9]+(?:\\.[0-9]+)?"), "AMOUNT_INVALID");
            BigDecimal result = new BigDecimal(value);
            require(result.stripTrailingZeros().scale() <= maximumScale, "AMOUNT_PRECISION_INVALID");
            return FinancialAmountRules.normalizeStorage(result);
        } catch (IllegalArgumentException exception) {
            throw new AllpayProtocolException("AMOUNT_INVALID", exception);
        }
    }

    private void requireAmount(BigDecimal actual, BigDecimal expected) throws AllpayProtocolException {
        require(expected != null && actual.compareTo(expected) == 0, "AMOUNT_MISMATCH");
    }

    private URI checkoutUrl(String value) throws AllpayProtocolException {
        int fragmentStart = value.indexOf('#');
        // Allpay embeds returnUrl verbatim inside its cashier fragment, including the Mobile hash route.
        String encoded = fragmentStart < 0 ? value
                : value.substring(0, fragmentStart + 1) + value.substring(fragmentStart + 1).replace("#", "%23");
        URI result = URI.create(encoded);
        requireUrl(result);
        return result;
    }

    private String requireUrl(URI uri) throws AllpayProtocolException {
        require(uri != null && uri.isAbsolute() && uri.getHost() != null && uri.getRawUserInfo() == null
                && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())),
                "URL_INVALID");
        return uri.toString();
    }

    private void requireEndpoint(URI endpoint) throws AllpayProtocolException {
        requireUrl(endpoint);
        require("https".equalsIgnoreCase(endpoint.getScheme()) && endpoint.getRawFragment() == null,
                "ENDPOINT_INVALID");
    }

    private void require(boolean valid, String code) throws AllpayProtocolException {
        if (!valid) {
            throw new AllpayProtocolException(code);
        }
    }

    private ProviderCallbackExecutor.CallbackCompletion recorded(String status) {
        return new ProviderCallbackExecutor.CallbackCompletion(ProviderCallbackLogResult.RECORDED, status);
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
            case APPLIED, DUPLICATE, RECORDED -> new ProviderCallbackExecutor.Acknowledgement(200, "SUCCESS");
            case INVALID -> new ProviderCallbackExecutor.Acknowledgement(400, "fail");
            case CONFLICT -> new ProviderCallbackExecutor.Acknowledgement(409, "fail");
            case PROCESSING_FAILED -> new ProviderCallbackExecutor.Acknowledgement(500, "fail");
        };
    }

    private static final class AllpayProtocolException extends Exception {
        private AllpayProtocolException(String message) {
            super(message);
        }

        private AllpayProtocolException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
