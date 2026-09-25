package com.gnilc.fission.payment.strategy.provider.dxpay;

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
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** DxPay V7 NGN protocol; synchronous responses are authenticated by HTTPS. */
@Component
public final class DxPayPaymentChannelStrategy implements PaymentChannelStrategy {
    private final ProviderInitiationExchange initiationExchange;
    private final PaymentProviderHttpClient httpClient;
    private final PaymentOrderQueryRateLimiter rateLimiter;
    private final DxPaySigner signer;
    private final ObjectMapper objectMapper;
    private final PaymentSubTransactionApplication subTransactions;
    private final ProviderCallbackExecutor callbackExecutor;
    private final Clock clock;

    public DxPayPaymentChannelStrategy(ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient, PaymentOrderQueryRateLimiter rateLimiter,
            DxPaySigner signer, ObjectMapper objectMapper,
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
        return PaymentProvider.DXPAY;
    }

    @Override
    public CollectionInitiationResult initiateCollection(CollectionInitiationRequest request)
            throws PaymentInitiationException {
        String body;
        try {
            require(request != null && request.getConfig() != null, "COLLECTION_CONFIG_MISSING");
            requireEndpoint(request.getConfig().getEndpoint());
            Map<String, String> fields = initiationFields(request.getConfig().getMchId(),
                    request.getConfig().getProviderChannelCode(), request.getTransactionNo(),
                    request.getAmount(), request.getInitiatedAt(), request.getCallbackUrl());
            fields.put("product_info", request.getTransactionNo());
            fields.put("acc_name", AccountRandom.randomName());
            fields.put("pay_email", AccountRandom.randomEmail());
            fields.put("pay_phone", AccountRandom.randomPhone());
            if (request.getRedirectUrl() != null) {
                fields.put("redirect_url", requireUrl(request.getRedirectUrl()));
            }
            body = signedBody(fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (DxPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("DXPAY_COLLECTION_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(), request.getConfig().getEndpoint(), body);
        try {
            Map<String, String> fields = initiationResult(response, request.getTransactionNo(), request.getAmount());
            URI checkout = URI.create(required(fields, "yul1"));
            requireUrl(checkout);
            return new CollectionInitiationResult(checkout, required(fields, "pay_serial_no"));
        } catch (DxPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationUncertainException("DXPAY_COLLECTION_RESPONSE_INVALID", exception);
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
                    request.getConfig().getProviderChannelCode(), request.getTransactionNo(),
                    request.getAmount(), request.getInitiatedAt(), request.getCallbackUrl());
            fields.put("acc_name", request.getRecipient().getAccountHolder());
            fields.put("acc_no", request.getRecipient().getAccountNumber());
            fields.put("bank_code", request.getRecipient().getProviderBankCode());
            fields.put("bank_name", request.getRecipient().getBankName());
            required(fields, "bank_name");
            fields.put("pay_method", "BANK");
            fields.put("pay_email", AccountRandom.randomEmail());
            body = signedBody(fields, request.getConfig().getSecret());
            PaymentTransactionDataRules.requireRequest(body);
        } catch (DxPayProtocolException | IllegalArgumentException exception) {
            throw new PaymentInitiationNotSentException("DXPAY_TRANSFER_REQUEST_INVALID", exception);
        }
        ProviderHttpResponse response = initiationExchange.executeJson(
                request.getTransactionNo(), request.getConfig().getEndpoint(), body);
        try {
            Map<String, String> fields = initiationResult(response, request.getTransactionNo(), request.getAmount());
            return new TransferInitiationResult(required(fields, "pay_serial_no"));
        } catch (DxPayProtocolException exception) {
            throw new PaymentInitiationUncertainException("DXPAY_TRANSFER_RESPONSE_INVALID", exception);
        }
    }

    @Override
    public CollectionOrderQueryResult queryCollectionOrder(CollectionOrderQueryRequest request)
            throws PaymentQueryException {
        try {
            Map<String, String> fields = queryOrder(request.getConfig(), request.getTransactionNo(),
                    request.getProviderTransactionNo());
            CollectionOrderStatus status = switch (required(fields, "status")) {
                case "0000" -> CollectionOrderStatus.SUCCEEDED;
                case "0001", "0010" -> CollectionOrderStatus.UNPAID;
                case "0003", "0005" -> CollectionOrderStatus.FAILED;
                default -> throw new DxPayProtocolException("COLLECTION_STATUS_INVALID");
            };
            BigDecimal amount = amount(required(fields, "amount"), 2);
            if (status == CollectionOrderStatus.SUCCEEDED) {
                require(amount.signum() > 0, "COLLECTION_PAID_AMOUNT_INVALID");
            }
            // DxPay does not return an original amount separately from the payment amount.
            return new CollectionOrderQueryResult(status, required(fields, "pay_serial_no"), null,
                    status == CollectionOrderStatus.SUCCEEDED ? amount : null);
        } catch (DxPayProtocolException exception) {
            throw new PaymentQueryExecutionException("DXPAY_COLLECTION_QUERY_INVALID: " + exception.getMessage(), exception);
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
                case "0000" -> TransferOrderStatus.SUCCEEDED;
                case "0001" -> TransferOrderStatus.PROCESSING;
                case "0005" -> TransferOrderStatus.FAILED;
                default -> throw new DxPayProtocolException("TRANSFER_STATUS_INVALID");
            };
            return new TransferOrderQueryResult(status, required(fields, "pay_serial_no"), amount);
        } catch (DxPayProtocolException exception) {
            throw new PaymentQueryExecutionException("DXPAY_TRANSFER_QUERY_INVALID: " + exception.getMessage(), exception);
        }
    }

    @Override
    public MchBalanceQueryResult queryMchBalance(MchBalanceQueryRequest request) throws PaymentQueryException {
        try {
            PaymentQueryConfig config = request.getConfig();
            Map<String, String> fields = query(config, queryFields(config));
            requireEqual(fields, "merchant_no", config.getMchId());
            return new MchBalanceQueryResult(null,
                    amount(required(fields, "frozen_amount"), FinancialAmountRules.STORAGE_SCALE),
                    amount(required(fields, "amount"), FinancialAmountRules.STORAGE_SCALE));
        } catch (DxPayProtocolException exception) {
            throw new PaymentQueryExecutionException("DXPAY_BALANCE_QUERY_INVALID: " + exception.getMessage(), exception);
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
                        BigDecimal paidAmount = amount(required(fields, "amount"), 2);
                        if ("0001".equals(status) || "0003".equals(status)
                                || "0005".equals(status) || "0010".equals(status)) {
                            return recorded(status);
                        }
                        require("0000".equals(status), "COLLECTION_STATUS_INVALID");
                        require(paidAmount.signum() > 0, "COLLECTION_PAID_AMOUNT_INVALID");
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.COLLECTION, context.getTransactionNo(),
                                PaymentSubTransactionType.INITIAL, PaymentSubTransactionOutcome.SUCCEEDED,
                                required(fields, "pay_serial_no"), required(fields, "pay_serial_no"),
                                paidAmount, PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (DxPayProtocolException exception) {
                        throw new InvalidPaymentCallbackException("DXPAY_CALLBACK_INVALID", exception);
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
                        if ("0001".equals(status)) {
                            return recorded(status);
                        }
                        PaymentSubTransactionOutcome outcome = switch (status) {
                            case "0000" -> PaymentSubTransactionOutcome.SUCCEEDED;
                            case "0005" -> PaymentSubTransactionOutcome.FAILED;
                            default -> throw new DxPayProtocolException("TRANSFER_STATUS_INVALID");
                        };
                        return completion(subTransactions.apply(new VerifiedPaymentSubTransaction(
                                PaymentOperation.TRANSFER, context.getTransactionNo(), null, outcome,
                                required(fields, "pay_serial_no"), required(fields, "pay_serial_no"),
                                context.getAmount(), PaymentCompletionSource.PROVIDER, null, null)));
                    } catch (DxPayProtocolException exception) {
                        throw new InvalidPaymentCallbackException("DXPAY_CALLBACK_INVALID", exception);
                    }
                }, this::acknowledgement);
    }

    private Map<String, String> verifiedCallback(HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot, String secret, String merchantNo,
            String reference, String providerReference) throws InvalidPaymentCallbackException, DxPayProtocolException {
        require("POST".equalsIgnoreCase(request.getMethod())
                && request.getContentType() != null
                && request.getContentType().toLowerCase(Locale.ROOT).startsWith("application/json"),
                "CALLBACK_TRANSPORT_INVALID");
        Map<String, String> fields = snapshot.requireSingleValueFields();
        require(signer.verify(fields, secret, required(fields, "sign")), "CALLBACK_SIGNATURE_INVALID");
        requireEqual(fields, "merchant_no", merchantNo);
        requireEqual(fields, "tran_flow", reference);
        requireProviderReference(fields, providerReference);
        return fields;
    }

    private Map<String, String> initiationFields(String merchantNo, String channelCode,
            String reference, BigDecimal amount, Instant initiatedAt, URI callback) throws DxPayProtocolException {
        require(reference != null && !reference.isBlank(), "REFERENCE_MISSING");
        require(channelCode != null && !channelCode.isBlank(), "CHANNEL_MISSING");
        require(amount != null && amount.signum() > 0, "AMOUNT_INVALID");
        Map<String, String> fields = commonFields(merchantNo, initiatedAt);
        fields.put("tran_flow", reference);
        fields.put("pay_type", channelCode);
        fields.put("amount", ProviderAmountFormatter.fixed(amount, 2));
        fields.put("notify_url", requireUrl(callback));
        return fields;
    }

    private Map<String, String> commonFields(String merchantNo, Instant instant) throws DxPayProtocolException {
        require(merchantNo != null && !merchantNo.isBlank(), "MERCHANT_MISSING");
        require(instant != null, "TIMESTAMP_MISSING");
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("version", "V7");
        fields.put("merchant_no", merchantNo);
        fields.put("tran_datetime", Long.toString(instant.toEpochMilli()));
        return fields;
    }

    private String signedBody(Map<String, String> fields, String secret) throws DxPayProtocolException {
        try {
            fields.put("sign", signer.sign(fields, secret));
            return objectMapper.writeValueAsString(fields);
        } catch (IOException | IllegalArgumentException exception) {
            throw new DxPayProtocolException("REQUEST_SERIALIZATION_INVALID", exception);
        }
    }

    private Map<String, String> queryFields(PaymentQueryConfig config)
            throws DxPayProtocolException, UnsupportedPaymentQueryException {
        if (config == null) {
            throw new UnsupportedPaymentQueryException();
        }
        requireEndpoint(config.getEndpoint());
        require(config.getSecret() != null && !config.getSecret().isBlank(), "QUERY_SECRET_MISSING");
        return commonFields(config.getMchId(), clock.instant());
    }

    private Map<String, String> queryOrder(PaymentQueryConfig config, String reference, String providerReference)
            throws DxPayProtocolException, PaymentQueryException {
        Map<String, String> fields = queryFields(config);
        require(reference != null && !reference.isBlank(), "REFERENCE_MISSING");
        fields.put("tran_flow", reference);
        QueryRateLimitDecision decision = rateLimiter.acquire(reference);
        require(decision != null, "QUERY_RATE_LIMIT_RESULT_MISSING");
        if (!decision.isAllowed()) {
            throw new PaymentOrderQueryRateLimitedException(decision.getRemaining());
        }
        Map<String, String> result = query(config, fields);
        requireEqual(result, "tran_flow", reference);
        requireProviderReference(result, providerReference);
        return result;
    }

    private Map<String, String> query(PaymentQueryConfig config, Map<String, String> fields)
            throws DxPayProtocolException, PaymentQueryExecutionException {
        try {
            Map<String, String> result = responseFields(httpClient.postJson(
                    config.getEndpoint(), signedBody(fields, config.getSecret())));
            requireEqual(result, "code", "0");
            return result;
        } catch (PaymentProviderTransportException exception) {
            throw new PaymentQueryExecutionException("DXPAY_QUERY_TRANSPORT_FAILURE", exception);
        }
    }

    private Map<String, String> initiationResult(ProviderHttpResponse response, String reference, BigDecimal amount)
            throws DxPayProtocolException {
        Map<String, String> fields = responseFields(response);
        // The docs do not define nonzero code semantics; an unknown result must not release a withdrawal hold.
        requireEqual(fields, "code", "0");
        requireEqual(fields, "tran_flow", reference);
        requireAmount(amount(required(fields, "amount"), 2), amount);
        String status = required(fields, "status");
        require("0001".equals(status) || "0000".equals(status), "INITIATION_STATUS_INVALID");
        return fields;
    }

    private Map<String, String> responseFields(ProviderHttpResponse response) throws DxPayProtocolException {
        require(response != null && response.getStatusCode() >= 200 && response.getStatusCode() < 300
                && response.getBody() != null, "HTTP_RESPONSE_INVALID");
        try {
            JsonNode root = objectMapper.readerFor(JsonNode.class)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION).readTree(response.getBody());
            require(root != null && root.isObject(), "RESPONSE_JSON_INVALID");
            Map<String, String> fields = new LinkedHashMap<>();
            var entries = root.fields();
            while (entries.hasNext()) {
                var entry = entries.next();
                JsonNode value = entry.getValue();
                if (value.isTextual() || value.isNumber()) {
                    fields.put(entry.getKey(), value.asText());
                }
            }
            return fields;
        } catch (IOException exception) {
            throw new DxPayProtocolException("RESPONSE_JSON_INVALID", exception);
        }
    }

    private String required(Map<String, String> fields, String name) throws DxPayProtocolException {
        String value = fields.get(name);
        require(value != null && !value.isBlank(), "FIELD_INVALID_" + name);
        return value;
    }

    private void requireEqual(Map<String, String> fields, String name, String expected) throws DxPayProtocolException {
        require(required(fields, name).equals(expected), "FIELD_MISMATCH_" + name);
    }

    private void requireProviderReference(Map<String, String> fields, String expected) throws DxPayProtocolException {
        String actual = required(fields, "pay_serial_no");
        require(expected == null || actual.equals(expected), "PROVIDER_TRANSACTION_MISMATCH");
    }

    private BigDecimal amount(String value, int maximumScale) throws DxPayProtocolException {
        try {
            require(value.matches("[0-9]+(?:\\.[0-9]+)?"), "AMOUNT_INVALID");
            BigDecimal result = new BigDecimal(value);
            require(result.stripTrailingZeros().scale() <= maximumScale, "AMOUNT_PRECISION_INVALID");
            return FinancialAmountRules.normalizeStorage(result);
        } catch (IllegalArgumentException exception) {
            throw new DxPayProtocolException("AMOUNT_INVALID", exception);
        }
    }

    private void requireAmount(BigDecimal actual, BigDecimal expected) throws DxPayProtocolException {
        require(expected != null && actual.compareTo(expected) == 0, "AMOUNT_MISMATCH");
    }

    private String requireUrl(URI uri) throws DxPayProtocolException {
        require(uri != null && uri.isAbsolute() && uri.getHost() != null && uri.getRawUserInfo() == null
                && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())),
                "URL_INVALID");
        return uri.toString();
    }

    private void requireEndpoint(URI endpoint) throws DxPayProtocolException {
        requireUrl(endpoint);
        require("https".equalsIgnoreCase(endpoint.getScheme()) && endpoint.getRawFragment() == null,
                "ENDPOINT_INVALID");
    }

    private void require(boolean valid, String code) throws DxPayProtocolException {
        if (!valid) {
            throw new DxPayProtocolException(code);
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
            case APPLIED, DUPLICATE, RECORDED -> new ProviderCallbackExecutor.Acknowledgement(200, "ok");
            case INVALID -> new ProviderCallbackExecutor.Acknowledgement(400, "fail");
            case CONFLICT -> new ProviderCallbackExecutor.Acknowledgement(409, "fail");
            case PROCESSING_FAILED -> new ProviderCallbackExecutor.Acknowledgement(500, "fail");
        };
    }

    private static final class DxPayProtocolException extends Exception {
        private DxPayProtocolException(String message) {
            super(message);
        }

        private DxPayProtocolException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
