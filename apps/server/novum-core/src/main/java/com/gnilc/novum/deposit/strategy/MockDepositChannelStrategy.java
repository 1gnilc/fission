package com.gnilc.novum.deposit.strategy;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.gnilc.novum.common.ip2.Ip2LocationService;
import com.gnilc.novum.deposit.callback.CallbackWrapper;
import com.gnilc.novum.deposit.config.PaymentProperties;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import com.gnilc.novum.deposit.service.DepositCompletionCommand;
import com.gnilc.novum.deposit.service.DepositCompletionService;
import com.gnilc.novum.deposit.service.PaymentCallbackLogService;
import com.gnilc.novum.deposit.service.PaymentTransactionService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Pattern;

/** 本地开发和自动化测试使用的 Mock Deposit Channel Strategy。 */
@Service
public class MockDepositChannelStrategy implements DepositChannelStrategy {
    private static final Pattern CONTROL_PATTERN = Pattern.compile("[\\p{Cc}\\p{Cf}]");
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("(?:0|[1-9][0-9]*)\\.[0-9]{2}");
    private static final Pattern LOWERCASE_HEX_PATTERN = Pattern.compile("[0-9a-f]{64}");
    private static final String SIGNATURE_HEADER = "X-Mock-Signature";

    private final PaymentProperties properties;
    private final HttpClient httpClient;
    private final PaymentTransactionService transactions;
    private final DepositCompletionService completion;
    private final PaymentCallbackLogService callbackLogs;
    private final Ip2LocationService ip2Location;
    private final Clock clock;

    public MockDepositChannelStrategy(PaymentProperties properties) {
        this(properties, null, null, null, null, Clock.systemUTC());
    }

    @Autowired
    public MockDepositChannelStrategy(
            PaymentProperties properties,
            PaymentTransactionService transactions,
            DepositCompletionService completion,
            PaymentCallbackLogService callbackLogs,
            Ip2LocationService ip2Location,
            Clock clock) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .build();
        this.transactions = transactions;
        this.completion = completion;
        this.callbackLogs = callbackLogs;
        this.ip2Location = ip2Location;
        this.clock = clock;
    }

    @Override
    public boolean supportsInitiate(DepositChannelBo channel, DepositBo deposit) {
        return channel != null
                && "MOCK".equals(channel.getCode())
                && parseHttpUrl(channel.getGateway()) != null;
    }

    @Override
    public DepositInitiateResult initiate(
            DepositChannelBo channel,
            DepositBo deposit,
            PaymentTransactionBo transaction) {
        URI gateway = parseHttpUrl(channel.getGateway());
        if (gateway == null) {
            throw new IllegalStateException("Mock Deposit gateway is invalid");
        }
        String requestBody = JSON.toJSONString(Map.of(
                "txnId", transaction.getTxnId(),
                "amount", deposit.getPrincipal().toPlainString(),
                "redirectUrl", transaction.getRedirectUrl(),
                "callbackUrl", transaction.getCallbackUrl()));
        HttpRequest request = HttpRequest.newBuilder(gateway)
                .timeout(properties.getResponseTimeout())
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(
                        requestBody, StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Mock Deposit provider rejected initiation");
            }
            JSONObject body = JSON.parseObject(response.body());
            String payUrl = body.getString("url");
            if (parseHttpUrl(payUrl) == null) {
                throw new IllegalStateException("Mock Deposit provider returned an invalid URL");
            }
            return new DepositInitiateResult(payUrl);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Mock Deposit initiation was interrupted", exception);
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Mock Deposit initiation failed", exception);
        }
    }

    @Override
    public boolean supportsCallback(CallbackWrapper request) {
        return request != null && request.getHeader(SIGNATURE_HEADER) != null;
    }

    @Override
    public void callback(CallbackWrapper request, HttpServletResponse response) throws IOException {
        byte[] rawBody = request.getCachedBody();
        String body = new String(rawBody, StandardCharsets.UTF_8);
        String pathTxnId = pathTxnId(request.getRequestURI());
        PaymentTransactionBo transaction = transactions.getByTxnId(pathTxnId, false);
        if (transaction == null) {
            writeResponse(response, 404, "not found");
            return;
        }
        JSONObject payload;
        try {
            payload = JSON.parseObject(body);
        } catch (RuntimeException exception) {
            reject(transaction, body, request.isTruncated(), PaymentCallbackResult.REJECTED,
                    "INVALID_BODY", 400, response);
            return;
        }
        if (!"MOCK".equals(transaction.getCode())) {
            reject(transaction, body, request.isTruncated(), PaymentCallbackResult.REJECTED,
                    "CHANNEL_MISMATCH", 400, response);
            return;
        }

        String bodyTxnId = payload.getString("txnId");
        String amount = payload.getString("amount");
        String status = payload.getString("status");
        if (!pathTxnId.equals(bodyTxnId)
                || amount == null
                || !AMOUNT_PATTERN.matcher(amount).matches()
                || !"SUCCESS".equals(status)) {
            reject(transaction, body, request.isTruncated(), PaymentCallbackResult.REJECTED,
                    "INVALID_PAYLOAD", 400, response);
            return;
        }
        if (!validSignature(rawBody, transaction.getSecret(), request.getHeader(SIGNATURE_HEADER))) {
            reject(transaction, body, request.isTruncated(), PaymentCallbackResult.REJECTED,
                    "INVALID_SIGNATURE", 401, response);
            return;
        }

        PaymentCallbackLogBo callbackLog = callbackLog(
                transaction, body, request.isTruncated(),
                PaymentCallbackResult.COMPLETED, "COMPLETED", 200);
        completion.complete(new DepositCompletionCommand(
                pathTxnId,
                new java.math.BigDecimal(amount),
                DepositCompletionSource.PROVIDER,
                null,
                callbackLog));
        writeResponse(response, 200, "success");
    }

    private void reject(
            PaymentTransactionBo transaction,
            String rawBody,
            boolean truncated,
            PaymentCallbackResult result,
            String message,
            int status,
            HttpServletResponse response) throws IOException {
        if (transaction != null) {
            PaymentCallbackLogBo log = callbackLog(
                    transaction, rawBody, truncated, result, message, status);
            if (!callbackLogs.appendIndependent(log)) {
                writeResponse(response, 500, "error");
                return;
            }
        }
        writeResponse(response, status, status == 401 ? "unauthorized" : "bad request");
    }

    private PaymentCallbackLogBo callbackLog(
            PaymentTransactionBo transaction,
            String rawBody,
            boolean truncated,
            PaymentCallbackResult result,
            String message,
            int status) {
        PaymentCallbackLogBo log = new PaymentCallbackLogBo();
        log.setCreateTime(clock.instant());
        log.setPaymentTransactionId(transaction.getId());
        log.setTxnId(transaction.getTxnId());
        log.setRawBody(rawBody);
        log.setResult(result);
        log.setMessage(message);
        log.setClientIp(ip2Location.getRequestIp());
        log.setHttpStatus(status);
        log.setTruncated(truncated);
        return log;
    }

    private boolean validSignature(byte[] body, String secret, String signature) {
        if (secret == null || signature == null
                || !LOWERCASE_HEX_PATTERN.matcher(signature).matches()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(body);
            byte[] actual = HexFormat.of().parseHex(signature);
            return MessageDigest.isEqual(expected, actual);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }

    private String pathTxnId(String requestUri) {
        int separator = requestUri == null ? -1 : requestUri.lastIndexOf('/');
        return separator < 0 ? "" : requestUri.substring(separator + 1);
    }

    private void writeResponse(HttpServletResponse response, int status, String body)
            throws IOException {
        response.setStatus(status);
        response.setContentType("text/plain");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }

    private URI parseHttpUrl(String value) {
        if (value == null || value.isBlank() || value.length() > 2048
                || CONTROL_PATTERN.matcher(value).find()) {
            return null;
        }
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            if (!uri.isAbsolute() || uri.getHost() == null || uri.getRawUserInfo() != null
                    || !("http".equalsIgnoreCase(scheme)
                    || "https".equalsIgnoreCase(scheme))) {
                return null;
            }
            return uri;
        } catch (URISyntaxException exception) {
            return null;
        }
    }
}
