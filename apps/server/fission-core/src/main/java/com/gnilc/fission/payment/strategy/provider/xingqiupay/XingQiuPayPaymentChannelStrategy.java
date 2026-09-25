package com.gnilc.fission.payment.strategy.provider.xingqiupay;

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
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.ProviderBank;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import com.gnilc.fission.utils.AccountRandom;
import com.gnilc.fission.utils.FinancialAmountRules;
import com.gnilc.fission.utils.PhoneNumberRules;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** XingQiuPay NGN protocol; synchronous responses are authenticated by HTTPS. */
@Component
public final class XingQiuPayPaymentChannelStrategy implements PaymentChannelStrategy {
    private static final String CURRENCY = "NGN";
    private final ProviderInitiationExchange initiationExchange;
    private final PaymentProviderHttpClient httpClient;
    private final PaymentOrderQueryRateLimiter orderQueryRateLimiter;
    private final XingQiuPaySigner signer;
    private final ObjectMapper objectMapper;
    private final PaymentSubTransactionApplication subTransactions;
    private final ProviderCallbackExecutor callbackExecutor;
    private final Clock clock;

    public XingQiuPayPaymentChannelStrategy(ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient, PaymentOrderQueryRateLimiter orderQueryRateLimiter,
            XingQiuPaySigner signer, ObjectMapper objectMapper, PaymentSubTransactionApplication subTransactions,
            ProviderCallbackExecutor callbackExecutor, Clock clock) {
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
        return PaymentProvider.XINGQIUPAY;
    }

    @Override
    public CollectionInitiationResult initiateCollection(CollectionInitiationRequest request)
            throws PaymentInitiationException {
        String body;
        String channel;
        Map<String, String> headers;
        try {
            require(request != null && request.getConfig() != null, "COLLECTION_CONFIG_MISSING");
            var config = request.getConfig();
            Map<String, String> fields = initiationFields(request.getTransactionNo(), request.getAmount(),
                    request.getCallbackUrl());
            fields.put("currency", CURRENCY);
            fields.put("customer_name", AccountRandom.randomName());
            fields.put("customer_email", AccountRandom.randomEmail());
            fields.put("customer_phone", AccountRandom.randomPhone());
            channel = selectChannel(config.getEndpoint(), "create", "payin", config.getAppId(), config.getSecret());
            fields.put("channel_code", channel);
            body = serialize(fields);
            headers = authentication(config.getAppId(), config.getSecret(), body);
        } catch (ProtocolException | PaymentProviderTransportException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("XINGQIUPAY_COLLECTION_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(request.getTransactionNo(),
                request.getConfig().getEndpoint(), body, headers);
        try {
            JsonNode data = initiationResult(response);
            bindOrder(data, request.getTransactionNo(), null, request.getAmount());
            requireEqual(data, "channel_code", channel);
            URI checkout = URI.create(required(data, "payment_url"));
            requireUrl(checkout, false);
            return new CollectionInitiationResult(checkout, required(data, "trade_no"));
        } catch (ProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationUncertainException("XINGQIUPAY_COLLECTION_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public TransferInitiationResult initiateTransfer(TransferInitiationRequest request)
            throws PaymentInitiationException {
        String body;
        Map<String, String> headers;
        try {
            require(request != null && request.getConfig() != null && request.getRecipient() != null,
                    "TRANSFER_CONFIG_MISSING");
            var config = request.getConfig();
            var recipient = request.getRecipient();
            Map<String, String> fields = initiationFields(request.getTransactionNo(), request.getAmount(),
                    request.getCallbackUrl());
            require(nonblank(recipient.getAccountHolder()), "RECIPIENT_NAME_MISSING");
            require(recipient.getAccountNumber() != null && recipient.getAccountNumber().matches("[0-9]{10}"),
                    "RECIPIENT_ACCOUNT_INVALID");
            require(nonblank(recipient.getProviderBankCode()), "RECIPIENT_BANK_MISSING");
            require("234".equals(recipient.getDialCode())
                    && PhoneNumberRules.isValid(recipient.getDialCode(), recipient.getPhone()), "RECIPIENT_PHONE_INVALID");
            fields.put("receiving_name", recipient.getAccountHolder());
            fields.put("receiving_account", recipient.getAccountNumber());
            fields.put("receiving_bank_code", recipient.getProviderBankCode());
            fields.put("receiving_phone", recipient.getDialCode() + recipient.getPhone());
            fields.put("receiving_email", AccountRandom.randomEmail());
            fields.put("channel_code", selectChannel(config.getEndpoint(), "create", "payout",
                    config.getAppId(), config.getSecret()));
            body = serialize(fields);
            headers = authentication(config.getAppId(), config.getSecret(), body);
        } catch (ProtocolException | PaymentProviderTransportException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("XINGQIUPAY_TRANSFER_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(request.getTransactionNo(),
                request.getConfig().getEndpoint(), body, headers);
        try {
            JsonNode data = initiationResult(response);
            bindOrder(data, request.getTransactionNo(), null, request.getAmount());
            return new TransferInitiationResult(required(data, "trade_no"));
        } catch (ProtocolException exception) {
            throw new PaymentInitiationUncertainException("XINGQIUPAY_TRANSFER_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public List<ProviderBank> queryBanks(PaymentQueryConfig config) throws PaymentQueryException {
        String stage = "CHANNEL_DISCOVERY";
        try {
            require(config != null, "BANK_QUERY_CONFIG_MISSING");
            String channel = selectChannel(config.getEndpoint(), "banks", "payout", config.getAppId(), config.getSecret());
            stage = "BANK_LIST";
            JsonNode data = query(config, Map.of("channel_code", channel));
            requireEqual(data, "currency", CURRENCY);
            JsonNode list = completeList(data);
            List<ProviderBank> banks = new ArrayList<>();
            for (JsonNode bank : list) {
                banks.add(new ProviderBank(required(bank, "bank_code"), required(bank, "bank_name")));
            }
            require(!banks.isEmpty(), "BANK_LIST_EMPTY");
            return List.copyOf(banks);
        } catch (ProtocolException exception) {
            throw new PaymentQueryExecutionException("XINGQIUPAY_BANK_QUERY_" + stage + "_FAILED: "
                    + exception.getMessage(), exception);
        } catch (PaymentProviderTransportException exception) {
            throw new PaymentQueryExecutionException("XINGQIUPAY_BANK_QUERY_" + stage + "_TRANSPORT_FAILED", exception);
        }
    }

    @Override
    public MchBalanceQueryResult queryMchBalance(MchBalanceQueryRequest request) throws PaymentQueryException {
        try {
            require(request != null, "BALANCE_QUERY_MISSING");
            JsonNode data = query(request.getConfig(), Map.of("currency", CURRENCY));
            requireEqual(data, "currency", CURRENCY);
            BigDecimal total = decimal(data, "balance");
            BigDecimal frozen = decimal(data, "frozen_balance");
            BigDecimal available = decimal(data, "available_balance");
            require(total.subtract(frozen).compareTo(available) == 0, "BALANCE_MISMATCH");
            return new MchBalanceQueryResult(total, frozen, available);
        } catch (ProtocolException | PaymentProviderTransportException exception) {
            throw new PaymentQueryExecutionException("XINGQIUPAY_BALANCE_QUERY_FAILED", exception);
        }
    }

    @Override
    public CollectionOrderQueryResult queryCollectionOrder(CollectionOrderQueryRequest request) throws PaymentQueryException {
        try {
            require(request != null, "COLLECTION_QUERY_MISSING");
            JsonNode data = queryOrder(request.getConfig(), request.getTransactionNo(),
                    request.getProviderTransactionNo(), request.getAmount());
            CollectionOrderStatus status = switch (integer(data, "status")) {
                case 0 -> CollectionOrderStatus.UNPAID;
                case 1 -> CollectionOrderStatus.SUCCEEDED;
                case 2, 3 -> CollectionOrderStatus.FAILED;
                default -> throw new ProtocolException("COLLECTION_STATUS_INVALID");
            };
            BigDecimal paid = decimal(data, "actual_amount");
            require(status != CollectionOrderStatus.SUCCEEDED || paid.signum() > 0, "PAID_AMOUNT_INVALID");
            return new CollectionOrderQueryResult(status, required(data, "trade_no"), decimal(data, "amount"), paid);
        } catch (ProtocolException | PaymentProviderTransportException exception) {
            throw new PaymentQueryExecutionException("XINGQIUPAY_COLLECTION_QUERY_FAILED", exception);
        }
    }

    @Override
    public TransferOrderQueryResult queryTransferOrder(TransferOrderQueryRequest request) throws PaymentQueryException {
        try {
            require(request != null, "TRANSFER_QUERY_MISSING");
            JsonNode data = queryOrder(request.getConfig(), request.getTransactionNo(),
                    request.getProviderTransactionNo(), request.getAmount());
            TransferOrderStatus status = switch (integer(data, "status")) {
                case 0, 1 -> TransferOrderStatus.PROCESSING;
                case 2 -> TransferOrderStatus.SUCCEEDED;
                case 3 -> TransferOrderStatus.FAILED;
                default -> throw new ProtocolException("TRANSFER_STATUS_INVALID");
            };
            return new TransferOrderQueryResult(status, required(data, "trade_no"), decimal(data, "amount"));
        } catch (ProtocolException | PaymentProviderTransportException exception) {
            throw new PaymentQueryExecutionException("XINGQIUPAY_TRANSFER_QUERY_FAILED", exception);
        }
    }

    @Override
    public void handleCollectionCallback(CollectionCallbackContext context, HttpServletRequest request,
            HttpServletResponse response) {
        callbackExecutor.executePlanned(provider(), PaymentOperation.COLLECTION, context.getPaymentTransactionId(),
                context.getTransactionNo(), request, response, snapshot -> {
                    try {
                        JsonNode data = verifiedCallback(request, snapshot, context.getConfig().getSecret(), "payin",
                                context.getTransactionNo(), context.getProviderTransactionNo());
                        requireAmount(decimal(data, "order_amount"), context.getAmount());
                        if (integer(data, "status") != 1) {
                            return recorded();
                        }
                        BigDecimal paid = decimal(data, "amount");
                        require(paid.signum() > 0, "PAID_AMOUNT_INVALID");
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.COLLECTION, context.getTransactionNo(), PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED, required(data, "trade_no"),
                                required(data, "trade_no"), paid, PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (ProtocolException exception) {
                        throw new InvalidPaymentCallbackException(exception.getMessage(), exception);
                    }
                }, this::acknowledgement);
    }

    @Override
    public void handleTransferCallback(TransferCallbackContext context, HttpServletRequest request,
            HttpServletResponse response) {
        callbackExecutor.executePlanned(provider(), PaymentOperation.TRANSFER, context.getPaymentTransactionId(),
                context.getTransactionNo(), request, response, snapshot -> {
                    try {
                        JsonNode data = verifiedCallback(request, snapshot, context.getConfig().getSecret(), "payout",
                                context.getTransactionNo(), context.getProviderTransactionNo());
                        requireAmount(decimal(data, "amount"), context.getAmount());
                        int status = integer(data, "status");
                        if (status != 2 && status != 3) {
                            return recorded();
                        }
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.TRANSFER, context.getTransactionNo(), null,
                                status == 2 ? PaymentSubTransactionOutcome.SUCCEEDED : PaymentSubTransactionOutcome.FAILED,
                                required(data, "trade_no"), required(data, "trade_no"), context.getAmount(),
                                PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (ProtocolException exception) {
                        throw new InvalidPaymentCallbackException(exception.getMessage(), exception);
                    }
                }, this::acknowledgement);
    }

    private JsonNode verifiedCallback(HttpServletRequest request, ProviderCallbackRequestSnapshot snapshot,
            String secret, String orderType, String transactionNo, String providerTransactionNo)
            throws ProtocolException, InvalidPaymentCallbackException {
        require("POST".equals(request.getMethod()) && request.getContentType() != null
                && request.getContentType().split(";", 2)[0].equalsIgnoreCase("application/json"), "CALLBACK_TRANSPORT_INVALID");
        String timestamp = singleHeader(request, "X-Timestamp");
        require(timestamp.matches("[0-9]{1,19}") && nonblank(secret), "CALLBACK_TIMESTAMP_INVALID");
        byte[] raw = snapshot.requireRawBody();
        require(signer.verifyCallback(raw, secret, timestamp, singleHeader(request, "X-Signature")), "CALLBACK_SIGNATURE_INVALID");
        JsonNode data = parse(new String(raw, StandardCharsets.UTF_8));
        require(data.path("timestamp").isIntegralNumber() && data.path("timestamp").asText().equals(timestamp),
                "CALLBACK_TIMESTAMP_MISMATCH");
        requireEqual(data, "order_type", orderType);
        requireEqual(data, "currency", CURRENCY);
        requireEqual(data, "merchant_order_no", transactionNo);
        requireProviderTransactionNo(required(data, "trade_no"), providerTransactionNo);
        return data;
    }

    private String singleHeader(HttpServletRequest request, String name) throws ProtocolException {
        var values = request.getHeaders(name);
        require(values != null && values.hasMoreElements(), "CALLBACK_HEADER_MISSING");
        String value = values.nextElement();
        require(nonblank(value) && !values.hasMoreElements(), "CALLBACK_HEADER_INVALID");
        return value;
    }

    private Map<String, String> initiationFields(String reference, BigDecimal amount, URI callback) throws ProtocolException {
        require(nonblank(reference), "REFERENCE_MISSING");
        require(amount != null && amount.signum() > 0 && amount.stripTrailingZeros().scale() <= 2, "AMOUNT_INVALID");
        requireUrl(callback, false);
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchant_order_no", reference);
        fields.put("amount", ProviderAmountFormatter.trimmed(amount, 2));
        fields.put("notify_url", callback.toString());
        return fields;
    }

    private String selectChannel(URI endpoint, String operation, String direction, String appId, String secret)
            throws ProtocolException, PaymentProviderTransportException {
        requireUrl(endpoint, true);
        require(endpoint.getQuery() == null && endpoint.getPath().endsWith("/" + direction + "/" + operation),
                "ENDPOINT_PATH_INVALID");
        // Discovery is part of this initiation protocol, using the same application and gateway.
        URI channels = endpoint.resolve("channels?currency=" + CURRENCY);
        JsonNode data = successfulData(httpClient.get(channels, authentication(appId, secret, "")));
        JsonNode list = completeList(data);
        for (JsonNode channel : list) {
            String usage = required(channel, "usage_type");
            if (CURRENCY.equals(required(channel, "currency")) && (direction.equals(usage) || "both".equals(usage))) {
                return required(channel, "channel_code");
            }
        }
        throw new ProtocolException("NGN_CHANNEL_UNAVAILABLE");
    }

    private JsonNode completeList(JsonNode data) throws ProtocolException {
        JsonNode list = data.path("list");
        require(list.isArray() && integer(data, "total") == list.size(), "LIST_INCOMPLETE");
        return list;
    }

    private Map<String, String> authentication(String appId, String secret, String body) throws ProtocolException {
        require(nonblank(appId) && nonblank(secret), "AUTHENTICATION_CONFIG_MISSING");
        String timestamp = Long.toString(clock.instant().getEpochSecond());
        String nonce = UUID.randomUUID().toString();
        return Map.of("X-App-ID", appId, "X-Secret-Key", secret, "X-Timestamp", timestamp, "X-Nonce", nonce,
                "X-Signature", signer.signRequest(appId, secret, timestamp, nonce, body));
    }

    private String serialize(Map<String, String> fields) throws ProtocolException {
        try {
            String body = objectMapper.writeValueAsString(fields);
            PaymentTransactionDataRules.requireRequest(body);
            return body;
        } catch (IOException exception) {
            throw new ProtocolException("REQUEST_SERIALIZATION_INVALID", exception);
        }
    }

    private JsonNode queryOrder(PaymentQueryConfig config, String reference, String providerReference, BigDecimal amount)
            throws ProtocolException, PaymentProviderTransportException, PaymentQueryException {
        require(nonblank(reference), "REFERENCE_MISSING");
        QueryRateLimitDecision decision = orderQueryRateLimiter.acquire(reference);
        require(decision != null, "QUERY_RATE_LIMIT_MISSING");
        if (!decision.isAllowed()) {
            throw new PaymentOrderQueryRateLimitedException(decision.getRemaining());
        }
        JsonNode data = query(config, Map.of("merchant_order_no", reference, "currency", CURRENCY));
        bindOrder(data, reference, providerReference, amount);
        return data;
    }

    private JsonNode query(PaymentQueryConfig config, Map<String, String> parameters)
            throws ProtocolException, PaymentProviderTransportException {
        require(config != null, "QUERY_CONFIG_MISSING");
        requireUrl(config.getEndpoint(), true);
        require(config.getEndpoint().getQuery() == null, "QUERY_ENDPOINT_INVALID");
        String query = parameters.entrySet().stream().map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(java.util.stream.Collectors.joining("&"));
        URI uri = URI.create(config.getEndpoint() + "?" + query);
        return successfulData(httpClient.get(uri, authentication(config.getAppId(), config.getSecret(), "")));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private JsonNode initiationResult(ProviderHttpResponse response) throws ProtocolException, PaymentInitiationException {
        JsonNode root = responseRoot(response);
        int code = integer(root, "code");
        if (code == 50001 || code == 40011) {
            throw new PaymentInitiationUncertainException("XINGQIUPAY_ORDER_REQUIRES_QUERY_" + code, null);
        }
        boolean rejected = switch (code) {
            case 40000, 40001, 40002, 40004, 40005, 40006, 40007, 40008,
                    40009, 40010, 40012, 40013, 40014, 40400, 50000 -> true;
            default -> false;
        };
        if (rejected) {
            // Provider messages may echo credentials or recipient data; retain only the documented error code.
            throw new PaymentInitiationRejectedException("XINGQIUPAY_REJECTED_" + code, "XingQiuPay code " + code, null);
        }
        require(code == 0 && root.path("data").isObject(), "INITIATION_RESPONSE_INVALID");
        return root.path("data");
    }

    private JsonNode successfulData(ProviderHttpResponse response) throws ProtocolException {
        JsonNode root = responseRoot(response);
        int code = integer(root, "code");
        require(code == 0, "QUERY_REJECTED_" + code);
        require(root.path("data").isObject(), "QUERY_DATA_INVALID");
        return root.path("data");
    }

    private JsonNode responseRoot(ProviderHttpResponse response) throws ProtocolException {
        require(response != null && response.getStatusCode() >= 200 && response.getStatusCode() < 300
                && response.getBody() != null, "HTTP_RESPONSE_INVALID");
        return parse(response.getBody());
    }

    private JsonNode parse(String body) throws ProtocolException {
        try {
            JsonNode root = objectMapper.readerFor(JsonNode.class).with(StreamReadFeature.STRICT_DUPLICATE_DETECTION).readTree(body);
            require(root != null && root.isObject(), "JSON_INVALID");
            return root;
        } catch (IOException exception) {
            throw new ProtocolException("JSON_INVALID", exception);
        }
    }

    private void bindOrder(JsonNode data, String reference, String providerReference, BigDecimal expectedAmount) throws ProtocolException {
        requireEqual(data, "currency", CURRENCY);
        requireEqual(data, "merchant_order_no", reference);
        requireProviderTransactionNo(required(data, "trade_no"), providerReference);
        requireAmount(decimal(data, "amount"), expectedAmount);
    }

    private void requireProviderTransactionNo(String actual, String expected) throws ProtocolException {
        require(expected == null || expected.equals(actual), "PROVIDER_TRANSACTION_MISMATCH");
    }

    private String required(JsonNode data, String name) throws ProtocolException {
        JsonNode value = data.path(name);
        require(value.isTextual() && nonblank(value.textValue()), "FIELD_INVALID_" + name);
        return value.textValue();
    }

    private int integer(JsonNode data, String name) throws ProtocolException {
        JsonNode value = data.path(name);
        require(value.isIntegralNumber() && value.canConvertToInt(), "FIELD_INVALID_" + name);
        return value.intValue();
    }

    private BigDecimal decimal(JsonNode data, String name) throws ProtocolException {
        String text = required(data, name);
        require(text.matches("[0-9]+(?:\\.[0-9]+)?"), "AMOUNT_INVALID");
        BigDecimal value = new BigDecimal(text);
        require(FinancialAmountRules.hasAtMostStorageScale(value), "AMOUNT_PRECISION_INVALID");
        return FinancialAmountRules.normalizeStorage(value);
    }

    private void requireAmount(BigDecimal actual, BigDecimal expected) throws ProtocolException {
        require(expected != null && actual.compareTo(expected) == 0, "AMOUNT_MISMATCH");
    }

    private void requireEqual(JsonNode data, String name, String expected) throws ProtocolException {
        require(required(data, name).equals(expected), "FIELD_MISMATCH_" + name);
    }

    private void requireUrl(URI uri, boolean endpoint) throws ProtocolException {
        boolean loopback = uri != null && "http".equalsIgnoreCase(uri.getScheme())
                && ("127.0.0.1".equals(uri.getHost()) || "localhost".equalsIgnoreCase(uri.getHost()));
        require(uri != null && uri.isAbsolute() && uri.getHost() != null && uri.getRawUserInfo() == null
                && ("https".equalsIgnoreCase(uri.getScheme()) || endpoint && loopback)
                && (!endpoint || uri.getFragment() == null), "URL_INVALID");
    }

    private boolean nonblank(String value) {
        return value != null && !value.isBlank();
    }

    private void require(boolean valid, String code) throws ProtocolException {
        if (!valid) {
            throw new ProtocolException(code);
        }
    }

    private ProviderCallbackExecutor.CallbackCompletion recorded() {
        return new ProviderCallbackExecutor.CallbackCompletion(ProviderCallbackLogResult.RECORDED, "NON_ACTIONABLE_STATUS");
    }

    private ProviderCallbackExecutor.CallbackCompletion completion(PaymentSubTransactionResult result) {
        return switch (result.getStatus()) {
            case APPLIED -> new ProviderCallbackExecutor.CallbackCompletion(ProviderCallbackLogResult.APPLIED, "APPLIED", result.getSubTransactionId());
            case DUPLICATE -> new ProviderCallbackExecutor.CallbackCompletion(ProviderCallbackLogResult.DUPLICATE, "DUPLICATE", result.getSubTransactionId());
            case CONFLICT -> new ProviderCallbackExecutor.CallbackCompletion(ProviderCallbackLogResult.CONFLICT, "CONFLICT", result.getSubTransactionId());
        };
    }

    private ProviderCallbackExecutor.Acknowledgement acknowledgement(ProviderCallbackLogResult result) {
        return switch (result) {
            case APPLIED, DUPLICATE, RECORDED -> new ProviderCallbackExecutor.Acknowledgement(200, "success");
            case INVALID -> new ProviderCallbackExecutor.Acknowledgement(400, "fail");
            case CONFLICT -> new ProviderCallbackExecutor.Acknowledgement(409, "fail");
            case PROCESSING_FAILED -> new ProviderCallbackExecutor.Acknowledgement(500, "fail");
        };
    }

    private static final class ProtocolException extends Exception {
        private ProtocolException(String message) {
            super(message);
        }

        private ProtocolException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
