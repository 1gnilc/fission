package com.gnilc.novum.payment.strategy.nekpay;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.novum.common.ip2.Ip2LocationService;
import com.gnilc.novum.payment.PaymentErrorSanitizer;
import com.gnilc.novum.payment.callback.CallbackProcessingResult;
import com.gnilc.novum.payment.callback.CollectionCallback;
import com.gnilc.novum.payment.callback.CollectionCallbackProcessor;
import com.gnilc.novum.payment.callback.CollectionOutcome;
import com.gnilc.novum.payment.callback.TransferCallback;
import com.gnilc.novum.payment.callback.TransferCallbackProcessor;
import com.gnilc.novum.payment.callback.TransferOutcome;
import com.gnilc.novum.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.novum.payment.http.PaymentProviderHttpClient;
import com.gnilc.novum.payment.http.ProviderHttpResponse;
import com.gnilc.novum.payment.service.ProviderCallbackLogService;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.payment.strategy.CollectionCallbackContext;
import com.gnilc.novum.payment.strategy.CollectionInitiationRequest;
import com.gnilc.novum.payment.strategy.CollectionInitiationResult;
import com.gnilc.novum.payment.strategy.PaymentChannelStrategy;
import com.gnilc.novum.payment.strategy.TransferCallbackContext;
import com.gnilc.novum.payment.strategy.TransferInitiationRequest;
import com.gnilc.novum.payment.strategy.TransferInitiationResult;
import com.gnilc.novum.payment.strategy.TransferInitiationStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class NekPayPaymentChannelStrategy implements PaymentChannelStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            NekPayPaymentChannelStrategy.class);
    private static final String VERSION = "1.0";
    private static final String SIGN_TYPE = "MD5";
    private static final String COLLECTION_BANK_CODE = "NGR044";
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final TypeReference<LinkedHashMap<String, Object>> JSON_MAP =
            new TypeReference<>() {
            };

    private final PaymentProviderHttpClient http;
    private final NekPaySigner signer;
    private final ObjectMapper objectMapper;
    private final CollectionCallbackProcessor collectionCallbacks;
    private final TransferCallbackProcessor transferCallbacks;
    private final ProviderCallbackLogService callbackLogs;
    private final PaymentTransactionService transactions;
    private final Ip2LocationService ip2Location;
    private final Clock clock;

    public NekPayPaymentChannelStrategy(
            PaymentProviderHttpClient http,
            NekPaySigner signer,
            ObjectMapper objectMapper,
            CollectionCallbackProcessor collectionCallbacks,
            TransferCallbackProcessor transferCallbacks,
            ProviderCallbackLogService callbackLogs,
            PaymentTransactionService transactions,
            Ip2LocationService ip2Location,
            Clock clock) {
        this.http = http;
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.collectionCallbacks = collectionCallbacks;
        this.transferCallbacks = transferCallbacks;
        this.callbackLogs = callbackLogs;
        this.transactions = transactions;
        this.ip2Location = ip2Location;
        this.clock = clock;
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.NEKPAY;
    }

    @Override
    public CollectionInitiationResult initiateCollection(
            CollectionInitiationRequest request) {
        requireCollectionRequest(request);
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("version", VERSION);
        fields.put("mch_id", request.config().mchId());
        fields.put("notify_url", request.callbackUrl().toString());
        fields.put("page_url", request.redirectUrl().toString());
        fields.put("mch_order_no", request.transactionNo());
        fields.put("pay_type", request.config().providerChannelCode());
        fields.put("trade_amount", amount(request.amount()));
        fields.put("order_date", date(request.initiatedAt()));
        fields.put("bank_code", COLLECTION_BANK_CODE);
        fields.put("goods_name", request.description());
        addSignature(fields, request.config().secret());

        Map<String, String> response = successResponse(
                http.postForm(request.config().endpoint(), fields),
                "Collection");
        if (!"SUCCESS".equals(response.get("respCode"))
                || !"1".equals(response.get("tradeResult"))) {
            throw new NekPayProtocolException("Collection initiation was rejected");
        }
        verifySignedResponse(response, request.config().secret());
        requireEqual(response, "mchId", request.config().mchId());
        requireEqual(response, "mchOrderNo", request.transactionNo());
        requireAmount(response, "oriAmount", request.amount());
        requireAmount(response, "tradeAmount", request.amount());
        requireInstant(response, "orderDate", request.initiatedAt());
        String providerTransactionNo = required(response, "orderNo");
        URI checkoutUrl = checkoutUrl(required(response, "payInfo"));
        return new CollectionInitiationResult(
                checkoutUrl, providerTransactionNo);
    }

    @Override
    public TransferInitiationResult initiateTransfer(
            TransferInitiationRequest request) {
        if (request == null) {
            throw new NekPayProtocolException("Transfer request is invalid");
        }
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("mch_id", request.config().mchId());
        fields.put("mch_transferId", request.transactionNo());
        fields.put("transfer_amount", amount(request.amount()));
        fields.put("apply_date", date(request.initiatedAt()));
        fields.put("bank_code", request.recipient().bankCode());
        fields.put("receive_name", request.recipient().accountHolder());
        fields.put("receive_account", request.recipient().accountNumber());
        fields.put("remark", request.description());
        fields.put("back_url", request.callbackUrl().toString());
        addSignature(fields, request.config().secret());

        ProviderHttpResponse raw = http.postForm(request.config().endpoint(), fields);
        Map<String, String> response = jsonResponse(raw, "Transfer");
        if ("FAIL".equals(response.get("respCode"))) {
            return new TransferInitiationResult(
                    TransferInitiationStatus.UNCERTAIN,
                    null,
                    safeProviderError(response.get("errorMsg")));
        }
        if (!"SUCCESS".equals(response.get("respCode"))) {
            throw new NekPayProtocolException("Transfer response status is invalid");
        }
        verifySignedResponse(response, request.config().secret());
        requireEqual(response, "mchId", request.config().mchId());
        requireEqual(response, "merTransferId", request.transactionNo());
        requireAmount(response, "transferAmount", request.amount());
        requireInstant(response, "applyDate", request.initiatedAt());
        required(response, "tradeResult");
        return new TransferInitiationResult(
                TransferInitiationStatus.ACCEPTED,
                required(response, "tradeNo"),
                null);
    }

    @Override
    public void handleCollectionCallback(
            CollectionCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        NekPayCallbackInput input = null;
        try {
            input = NekPayCallbackInput.read(request, objectMapper);
            Map<String, String> fields = input.singleValues();
            verifySignedResponse(fields, context.config().secret());
            requireEqual(fields, "tradeResult", "1");
            requireEqual(fields, "mchId", context.config().mchId());
            requireEqual(fields, "mchOrderNo", context.transactionNo());
            requireAmount(fields, "oriAmount", context.amount());
            requireAmount(fields, "amount", context.amount());
            requireInstant(fields, "orderDate", context.initiatedAt());
            String providerTransactionNo = required(fields, "orderNo");
            requireProviderTransactionNo(
                    context.providerTransactionNo(), providerTransactionNo);
            CallbackProcessingResult result = collectionCallbacks.process(
                    new CollectionCallback(
                            context.transactionNo(),
                            providerTransactionNo,
                            decimal(fields, "oriAmount"),
                            decimal(fields, "amount"),
                            CollectionOutcome.SUCCEEDED));
            acknowledge(context.transactionNo(), input, result, response);
        } catch (NekPayProtocolException exception) {
            String message = invalidCallbackMessage(exception);
            LOGGER.warn(
                    "Provider Collection Callback rejected: transactionNo={}, reason={}",
                    context.transactionNo(),
                    message);
            reject(context.transactionNo(), input,
                    ProviderCallbackLogResult.INVALID,
                    message, 400, response);
        } catch (RuntimeException exception) {
            reject(context.transactionNo(), input,
                    ProviderCallbackLogResult.PROCESSING_FAILED,
                    "PROCESSING_FAILED", 500, response);
        }
    }

    @Override
    public void handleTransferCallback(
            TransferCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        NekPayCallbackInput input = null;
        try {
            input = NekPayCallbackInput.read(request, objectMapper);
            Map<String, String> fields = input.singleValues();
            verifyCallbackSignature(fields, context.config().secret(), false);
            requireEqual(fields, "respCode", "SUCCESS");
            requireEqual(fields, "version", VERSION);
            requireEqual(fields, "merNo", context.config().mchId());
            requireEqual(fields, "merTransferId", context.transactionNo());
            requireAmount(fields, "transferAmount", context.amount());
            requireInstant(fields, "applyDate", context.initiatedAt());
            String providerTransactionNo = required(fields, "tradeNo");
            requireProviderTransactionNo(
                    context.providerTransactionNo(), providerTransactionNo);
            TransferOutcome outcome = transferOutcome(
                    required(fields, "tradeResult"));
            CallbackProcessingResult result = transferCallbacks.process(
                    new TransferCallback(
                            context.transactionNo(),
                            providerTransactionNo,
                            decimal(fields, "transferAmount"),
                            outcome));
            acknowledge(context.transactionNo(), input, result, response);
        } catch (NekPayProtocolException exception) {
            String message = invalidCallbackMessage(exception);
            LOGGER.warn(
                    "Provider Transfer Callback rejected: transactionNo={}, reason={}",
                    context.transactionNo(),
                    message);
            reject(context.transactionNo(), input,
                    ProviderCallbackLogResult.INVALID,
                    message, 400, response);
        } catch (RuntimeException exception) {
            reject(context.transactionNo(), input,
                    ProviderCallbackLogResult.PROCESSING_FAILED,
                    "PROCESSING_FAILED", 500, response);
        }
    }

    private void acknowledge(
            String transactionNo,
            NekPayCallbackInput input,
            CallbackProcessingResult result,
            HttpServletResponse response) throws IOException {
        if (result == CallbackProcessingResult.OUTCOME_CONFLICT) {
            LOGGER.error(
                    "Provider callback outcome conflict requires reconciliation: transactionNo={}",
                    transactionNo);
            reject(transactionNo, input,
                    ProviderCallbackLogResult.OUTCOME_CONFLICT,
                    "OUTCOME_CONFLICT", 409, response);
            return;
        }
        ProviderCallbackLogResult logResult = result == CallbackProcessingResult.APPLIED
                ? ProviderCallbackLogResult.APPLIED
                : ProviderCallbackLogResult.DUPLICATE;
        if (append(transactionNo, input, logResult,
                logResult.getValue(), 200)) {
            write(response, 200, "success");
        } else {
            write(response, 500, "failure");
        }
    }

    private void reject(
            String transactionNo,
            NekPayCallbackInput input,
            ProviderCallbackLogResult result,
            String message,
            int status,
            HttpServletResponse response) throws IOException {
        if (append(transactionNo, input, result, message, status)) {
            write(response, status, "failure");
        } else {
            write(response, 500, "failure");
        }
    }

    private boolean append(
            String transactionNo,
            NekPayCallbackInput input,
            ProviderCallbackLogResult result,
            String message,
            int status) {
        try {
            ProviderCallbackLogBo log = new ProviderCallbackLogBo();
            log.setCreateTime(clock.instant());
            var transaction = transactions.getByTransactionNo(transactionNo, false);
            if (transaction == null) {
                return false;
            }
            log.setPaymentTransactionId(transaction.getId());
            log.setTransactionNo(transactionNo);
            log.setPayload(input == null ? "" : input.payload());
            log.setContentType(input == null ? null : input.contentType());
            log.setResult(result);
            log.setMessage(message);
            log.setClientIp(ip2Location.getRequestIp());
            log.setHttpStatus(status);
            log.setTruncated(input != null && input.truncated());
            return callbackLogs.appendIndependent(log);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private void addSignature(Map<String, String> fields, String secret) {
        fields.put("sign_type", SIGN_TYPE);
        fields.put("sign", signer.sign(fields, secret));
    }

    private Map<String, String> successResponse(
            ProviderHttpResponse response,
            String operation) {
        Map<String, String> fields = jsonResponse(response, operation);
        if ("FAIL".equals(fields.get("respCode"))) {
            throw new NekPayProtocolException(operation + " initiation was rejected");
        }
        return fields;
    }

    private Map<String, String> jsonResponse(
            ProviderHttpResponse response,
            String operation) {
        if (response == null
                || response.statusCode() < 200
                || response.statusCode() >= 300
                || response.body() == null) {
            throw new NekPayProtocolException(operation + " HTTP response is invalid");
        }
        try {
            Map<String, Object> raw = objectMapper.readValue(response.body(), JSON_MAP);
            Map<String, String> fields = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : raw.entrySet()) {
                Object value = entry.getValue();
                if (value == null) {
                    fields.put(entry.getKey(), null);
                } else if (value instanceof String
                        || value instanceof Number
                        || value instanceof Boolean) {
                    fields.put(entry.getKey(), value.toString());
                } else {
                    throw new NekPayProtocolException(
                            operation + " JSON field is invalid");
                }
            }
            return fields;
        } catch (IOException exception) {
            throw new NekPayProtocolException(
                    operation + " JSON response is invalid", exception);
        }
    }

    private void verifySignedResponse(
            Map<String, String> fields,
            String secret) {
        verifyCallbackSignature(fields, secret, true);
    }

    private void verifyCallbackSignature(
            Map<String, String> fields,
            String secret,
            boolean requireSignType) {
        String signType = fields.get("signType");
        if (requireSignType) {
            requireEqual(fields, "signType", SIGN_TYPE);
        } else if (signType != null && !SIGN_TYPE.equals(signType)) {
            throw new NekPayProtocolException("NekPay signature type is invalid");
        }
        String signature = required(fields, "sign");
        if (!signer.verify(fields, secret, signature)) {
            throw new NekPayProtocolException("NekPay signature is invalid");
        }
    }

    private void requireCollectionRequest(CollectionInitiationRequest request) {
        if (request == null
                || request.config() == null
                || request.config().endpoint() == null
                || request.callbackUrl() == null
                || request.redirectUrl() == null
                || request.amount() == null
                || request.initiatedAt() == null
                || StringUtils.isAnyBlank(
                request.config().mchId(),
                request.config().providerChannelCode(),
                request.config().secret(),
                request.transactionNo(),
                request.description())) {
            throw new NekPayProtocolException("Collection request is invalid");
        }
    }

    private String required(Map<String, String> fields, String name) {
        String value = fields.get(name);
        if (StringUtils.isBlank(value)) {
            throw new NekPayProtocolException("Required NekPay field is missing");
        }
        return value;
    }

    private void requireEqual(
            Map<String, String> fields,
            String name,
            String expected) {
        if (!expected.equals(required(fields, name))) {
            throw new NekPayProtocolException("NekPay field does not match");
        }
    }

    private void requireAmount(
            Map<String, String> fields,
            String name,
            BigDecimal expected) {
        if (decimal(fields, name).compareTo(expected) != 0) {
            throw new NekPayProtocolException("NekPay amount does not match");
        }
    }

    private BigDecimal decimal(Map<String, String> fields, String name) {
        try {
            return new BigDecimal(required(fields, name));
        } catch (NumberFormatException exception) {
            throw new NekPayProtocolException("NekPay amount is invalid", exception);
        }
    }

    private void requireInstant(
            Map<String, String> fields,
            String name,
            Instant expected) {
        try {
            Instant actual = LocalDateTime.parse(
                            required(fields, name), DATE_FORMATTER)
                    .toInstant(ZoneOffset.UTC);
            if (!actual.equals(expected)) {
                throw new NekPayProtocolException("NekPay date does not match");
            }
        } catch (DateTimeParseException exception) {
            throw new NekPayProtocolException("NekPay date is invalid", exception);
        }
    }

    private void requireProviderTransactionNo(
            String expected,
            String actual) {
        if (expected != null && !expected.equals(actual)) {
            throw new NekPayProtocolException(
                    "Provider Transaction Number does not match");
        }
    }

    private TransferOutcome transferOutcome(String value) {
        if ("1".equals(value)) {
            return TransferOutcome.SUCCEEDED;
        }
        if ("2".equals(value) || "3".equals(value)) {
            return TransferOutcome.FAILED;
        }
        throw new NekPayProtocolException("Transfer outcome is not final");
    }

    private URI checkoutUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (!uri.isAbsolute()
                    || !"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null
                    || uri.getRawUserInfo() != null
                    || uri.getFragment() != null) {
                throw new NekPayProtocolException("Checkout URL is invalid");
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            throw new NekPayProtocolException("Checkout URL is invalid", exception);
        }
    }

    private String amount(BigDecimal value) {
        return value.setScale(2).toPlainString();
    }

    private String date(Instant value) {
        return DATE_FORMATTER.format(value.atOffset(ZoneOffset.UTC));
    }

    private String safeProviderError(String value) {
        return "NekPay: " + PaymentErrorSanitizer.sanitize(
                value, "transfer initiation result is uncertain.");
    }

    private String invalidCallbackMessage(NekPayProtocolException exception) {
        return "INVALID_CALLBACK: " + PaymentErrorSanitizer.sanitize(
                exception.getMessage(), "protocol validation failed");
    }

    private void write(
            HttpServletResponse response,
            int status,
            String body) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status);
        response.setContentType("text/plain");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }

}
