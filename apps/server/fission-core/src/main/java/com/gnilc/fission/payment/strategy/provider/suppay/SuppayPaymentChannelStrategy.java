package com.gnilc.fission.payment.strategy.provider.suppay;

import com.gnilc.common.utils.DecimalUtils;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.PaymentTransactionDataRules;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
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
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.callback.InvalidPaymentCallbackException;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackRequestSnapshot;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Suppay 协议适配器。 */
@Component
public final class SuppayPaymentChannelStrategy
        implements PaymentChannelStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(SuppayPaymentChannelStrategy.class);
    private static final TypeReference<LinkedHashMap<String, Object>> JSON_MAP =
            new TypeReference<>() {
            };
    private static final Pattern PAYEE_NAME = Pattern.compile(
            "[A-Za-z]+(?: [A-Za-z]+)*");
    private static final Pattern CALLBACK_AMOUNT = Pattern.compile(
            "(?:0|[1-9]\\d*|[1-9]\\d{0,2}(?:,\\d{3})+)(?:\\.\\d{1,2})?");
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(ZoneOffset.UTC);

    private final ProviderInitiationExchange initiationExchange;
    private final PaymentProviderHttpClient httpClient;
    private final MchMd5Signer signer;
    private final ObjectMapper objectMapper;
    private final PaymentSubTransactionApplication subTransactions;
    private final ProviderCallbackExecutor callbackExecutor;
    private final Clock clock;

    public SuppayPaymentChannelStrategy(
            ProviderInitiationExchange initiationExchange,
            PaymentProviderHttpClient httpClient,
            MchMd5Signer signer,
            ObjectMapper objectMapper,
            PaymentSubTransactionApplication subTransactions,
            ProviderCallbackExecutor callbackExecutor,
            Clock clock) {
        this.initiationExchange = initiationExchange;
        this.httpClient = httpClient;
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.subTransactions = subTransactions;
        this.callbackExecutor = callbackExecutor;
        this.clock = clock;
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.SUPPAY;
    }

    @Override
    public CollectionInitiationResult initiateCollection(
            CollectionInitiationRequest request)
            throws PaymentInitiationException {
        String transactionNo = PaymentErrorSanitizer.transactionNo(
                request == null ? null : request.getTransactionNo());
        long started = System.nanoTime();
        String phase = "REQUEST_BUILD";
        Map<String, String> responseFields = null;
        LOGGER.info("event=payment.initiation.started provider={} operation=COLLECTION transactionNo={}",
                provider(), transactionNo);
        LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION transactionNo={} phase={}",
                provider(), transactionNo, phase);
        try {
            PreparedRequest prepared;
            try {
                prepared = prepareCollectionRequest(request);
            } catch (SuppayProtocolException | IllegalArgumentException exception) {
                throw new PaymentInitiationNotSentException(
                        "INITIATION_REQUEST_INVALID", exception);
            }
            phase = "PROVIDER_EXCHANGE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                    + "transactionNo={} phase={}",
                    provider(), transactionNo, phase);
            ProviderHttpResponse response = initiationExchange.execute(
                    provider(), PaymentOperation.COLLECTION, request.getTransactionNo(),
                    request.getConfig().getEndpoint(),
                    prepared.getEncodedBody());
            try {
                phase = "RESPONSE_PARSE";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                LinkedHashMap<String, String> fields = parseJson(response);
                responseFields = fields;
                phase = "PROVIDER_CODE_CHECK";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                String code = required(fields, "code");
                LOGGER.debug("event=payment.provider.code provider={} operation=COLLECTION transactionNo={} "
                        + "providerCode={}",
                        provider(), transactionNo, PaymentErrorSanitizer.sanitize(code, "missing"));
                if ("FAIL".equals(code)) {
                    throw new PaymentInitiationUncertainException(
                            "PROVIDER_RESP_CODE_FAIL", null);
                }
                requireEqual(fields, "code", "SUCCESS");
                phase = "RESPONSE_VERIFY";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                verifySignedFields(
                        fields, prepared.getSecret(), Set.of("tradeResult"));
                phase = "RESPONSE_BIND";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                validateCollectionResponseBinding(fields, request);
                phase = "PROVIDER_RESULT";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                String message = required(fields, "msg");
                if (!"success".equals(message)) {
                    LOGGER.warn("event=payment.provider.rejected provider={} operation=COLLECTION "
                            + "transactionNo={} phase=PROVIDER_RESULT providerCode={} providerReason={}",
                            provider(), transactionNo, PaymentErrorSanitizer.sanitize(code, "missing"),
                            PaymentErrorSanitizer.sanitize(message, "missing"));
                    throw new PaymentInitiationRejectedException(
                            "PROVIDER_REJECTED", message, null);
                }
                phase = "RESULT_MAP";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                var initiated = new CollectionInitiationResult(
                        checkoutUrl(required(fields, "payInfo")),
                        required(fields, "ptOrderNo"));
                LOGGER.info("event=payment.initiation.completed provider={} operation=COLLECTION "
                        + "transactionNo={} outcome=ACCEPTED elapsedMs={}",
                        provider(), transactionNo, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                return initiated;
            } catch (PaymentInitiationException exception) {
                throw exception;
            } catch (SuppayProtocolException exception) {
                throw new PaymentInitiationUncertainException(
                        "COLLECTION_RESPONSE_INVALID", exception);
            }

        } catch (PaymentInitiationException exception) {
            String outcome = exception instanceof PaymentInitiationRejectedException ? "REJECTED"
                    : exception instanceof PaymentInitiationNotSentException ? "NOT_SENT" : "UNCERTAIN";
            LOGGER.warn("event=payment.initiation.failed provider={} operation=COLLECTION transactionNo={} "
                    + "phase={} outcome={} code={} providerCode={} tradeResult={} providerReason={} "
                    + "elapsedMs={} stack={}",
                    provider(), transactionNo, phase, outcome, PaymentErrorSanitizer.reason(exception),
                    PaymentErrorSanitizer.sanitize(responseFields == null ? null : responseFields.get("code"), "missing"),
                    PaymentErrorSanitizer.sanitize(responseFields == null ? null : responseFields.get("tradeResult"), "missing"),
                    exception instanceof PaymentInitiationRejectedException rejected
                            ? rejected.getSanitizedProviderReason()
                            : PaymentErrorSanitizer.sanitize(responseFields == null ? null : responseFields.get("msg"), "none"),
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
        Map<String, String> responseFields = null;
        LOGGER.info("event=payment.initiation.started provider={} operation=TRANSFER transactionNo={}",
                provider(), transactionNo);
        LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER transactionNo={} phase={}",
                provider(), transactionNo, phase);
        try {
            PreparedRequest prepared;
            try {
                prepared = prepareTransferRequest(request);
            } catch (SuppayProtocolException | IllegalArgumentException exception) {
                throw new PaymentInitiationNotSentException(
                        "INITIATION_REQUEST_INVALID", exception);
            }
            phase = "PROVIDER_EXCHANGE";
            LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                    + "transactionNo={} phase={}",
                    provider(), transactionNo, phase);
            ProviderHttpResponse response = initiationExchange.execute(
                    provider(), PaymentOperation.TRANSFER, request.getTransactionNo(),
                    request.getConfig().getEndpoint(),
                    prepared.getEncodedBody());
            try {
                phase = "RESPONSE_PARSE";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                LinkedHashMap<String, String> fields = parseJson(response);
                responseFields = fields;
                phase = "PROVIDER_CODE_CHECK";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                String code = required(fields, "code");
                LOGGER.debug("event=payment.provider.code provider={} operation=TRANSFER transactionNo={} "
                        + "providerCode={}",
                        provider(), transactionNo, PaymentErrorSanitizer.sanitize(code, "missing"));
                if ("FAIL".equals(code)) {
                    throw new PaymentInitiationUncertainException(
                            "PROVIDER_RESP_CODE_FAIL", null);
                }
                requireEqual(fields, "code", "SUCCESS");
                /*
                 * Suppay 代付请求和 Callback 使用代付密钥，但真实同步响应固定使用
                 * 代收密钥签名。这里只改变同步响应验签，禁止把代收密钥用于请求或
                 * Callback，也不要把这条 Provider 特例下沉到通用 MCH-MD5 签名器。
                 */
                phase = "RESPONSE_VERIFY";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                verifySignedFields(
                        fields, request.getConfig().getCollectionSecret());
                phase = "RESPONSE_BIND";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                validateTransferResponseBinding(fields, request);
                String providerTransactionNo = required(fields, "ptOrderNo");
                required(fields, "applyDate");
                phase = "PROVIDER_RESULT";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                if (!"0".equals(required(fields, "tradeResult"))) {
                    throw new PaymentInitiationUncertainException(
                            "INVALID_TRADE_RESULT", null);
                }
                phase = "RESULT_MAP";
                LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER "
                        + "transactionNo={} phase={}",
                        provider(), transactionNo, phase);
                var initiated = new TransferInitiationResult(providerTransactionNo);
                LOGGER.info("event=payment.initiation.completed provider={} operation=TRANSFER "
                        + "transactionNo={} outcome=ACCEPTED elapsedMs={}",
                        provider(), transactionNo, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                return initiated;
            } catch (PaymentInitiationException exception) {
                throw exception;
            } catch (SuppayProtocolException exception) {
                throw new PaymentInitiationUncertainException(
                        "TRANSFER_RESPONSE_INVALID", exception);
            }

        } catch (PaymentInitiationException exception) {
            String outcome = exception instanceof PaymentInitiationRejectedException ? "REJECTED"
                    : exception instanceof PaymentInitiationNotSentException ? "NOT_SENT" : "UNCERTAIN";
            LOGGER.warn("event=payment.initiation.failed provider={} operation=TRANSFER transactionNo={} "
                    + "phase={} outcome={} code={} providerCode={} tradeResult={} providerReason={} "
                    + "elapsedMs={} stack={}",
                    provider(), transactionNo, phase, outcome, PaymentErrorSanitizer.reason(exception),
                    PaymentErrorSanitizer.sanitize(responseFields == null ? null : responseFields.get("code"), "missing"),
                    PaymentErrorSanitizer.sanitize(responseFields == null ? null : responseFields.get("tradeResult"), "missing"),
                    exception instanceof PaymentInitiationRejectedException rejected
                            ? rejected.getSanitizedProviderReason()
                            : PaymentErrorSanitizer.sanitize(responseFields == null ? null : responseFields.get("msg"), "none"),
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
    public TransferOrderQueryResult queryTransferOrder(
            TransferOrderQueryRequest request) throws PaymentQueryException {
        LOGGER.info("event=payment.query.stopped provider={} queryType=TRANSFER_ORDER transactionNo={} "
                + "queryResult=UNSUPPORTED",
                provider(), PaymentErrorSanitizer.transactionNo(request == null ? null : request.getTransactionNo()));
        throw new UnsupportedPaymentQueryException();
    }

    @Override
    public MchBalanceQueryResult queryMchBalance(
            MchBalanceQueryRequest request) throws PaymentQueryException {
        Long channelId = request == null ? null : request.getPaymentChannelId();
        long started = System.nanoTime();
        String phase = "REQUEST_BUILD";
        LOGGER.info("event=payment.query.started provider={} queryType=MCH_BALANCE paymentChannelId={}", provider(), channelId);
        try {
            PreparedQuery prepared = prepareBalanceQuery(request);
            phase = "HTTP_EXCHANGE";
            long sent = System.nanoTime();
            LOGGER.info("event=payment.query.http.started provider={} queryType=MCH_BALANCE paymentChannelId={} "
                    + "method=POST endpoint={}",
                    provider(), channelId, PaymentErrorSanitizer.endpoint(prepared.getEndpoint()));
            ProviderHttpResponse response = httpClient.postForm(prepared.getEndpoint(), prepared.getEncodedBody());
            LOGGER.info("event=payment.query.http.received provider={} queryType=MCH_BALANCE paymentChannelId={} "
                    + "httpStatus={} contentType={} bodyBytes={} bodySha256={} elapsedMs={}",
                    provider(), channelId, response == null ? null : response.getStatusCode(),
                    response == null ? "missing" : PaymentErrorSanitizer.sanitize(response.getContentType(), "missing"),
                    response == null ? null : response.getBodyBytes(), response == null ? null : response.getBodySha256(),
                    (System.nanoTime() - sent) / 1_000_000);
            phase = "HTTP_STATUS";
            requireSuccessfulQueryResponse(response);
            phase = "RESPONSE_PARSE";
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            LinkedHashMap<String, String> fields = parseJson(response);
            phase = "PROVIDER_RESULT";
            if (!"SUCCESS".equals(fields.get("code"))) {
                LOGGER.warn("event=payment.query.provider.rejected provider={} queryType=MCH_BALANCE "
                        + "paymentChannelId={} responseVerified=false providerCode={} providerReason={}",
                        provider(), channelId, PaymentErrorSanitizer.sanitize(fields.get("code"), "missing"),
                        PaymentErrorSanitizer.sanitize(fields.get("msg"), "missing"));
            }
            requireEqual(fields, "code", "SUCCESS");
            phase = "RESPONSE_VERIFY";
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            verifySignedFields(fields, prepared.getSecret());
            phase = "RESPONSE_BIND";
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            requireEqual(fields, "mch_id", prepared.getMchId());
            phase = "RESULT_MAPPING";
            BigDecimal balance = decimal(fields, "balance");
            if (balance.signum() < 0) {
                throw new SuppayProtocolException("BALANCE_INVALID");
            }
            LOGGER.info("event=payment.query.completed provider={} queryType=MCH_BALANCE paymentChannelId={} "
                    + "queryResult=SUCCEEDED elapsedMs={}",
                    provider(), channelId, (System.nanoTime() - started) / 1_000_000);
            return new MchBalanceQueryResult(null, null, balance);
        } catch (PaymentProviderTransportException | SuppayProtocolException | IllegalArgumentException exception) {
            logBalanceQueryFailure(channelId, phase, started, exception);
            throw new PaymentQueryExecutionException("PAYMENT_QUERY_EXECUTION_FAILED", exception);
        } catch (RuntimeException exception) {
            logBalanceQueryFailure(channelId, phase, started, exception);
            throw exception;
        }
    }

    private void logBalanceQueryFailure(Long channelId, String phase, long started, Exception exception) {
        var logger = exception instanceof PaymentProviderTransportException
                || exception instanceof RuntimeException && !(exception instanceof IllegalArgumentException)
                ? LOGGER.atError() : LOGGER.atWarn();
        logger.log("event=payment.query.failed provider={} queryType=MCH_BALANCE paymentChannelId={} phase={} "
                + "reason={} elapsedMs={} stack={}",
                provider(), channelId, phase, PaymentErrorSanitizer.reason(exception),
                (System.nanoTime() - started) / 1_000_000, PaymentErrorSanitizer.stackTrace(exception));
    }

    @Override
    public void handleCollectionCallback(
            CollectionCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) {
        callbackExecutor.execute(
                provider(),
                PaymentOperation.COLLECTION,
                context == null ? null : context.getPaymentTransactionId(),
                context == null ? null : context.getTransactionNo(),
                request,
                response,
                snapshot -> processCollectionCallback(
                        context, request, snapshot),
                this::acknowledgement);
    }

    @Override
    public void handleTransferCallback(
            TransferCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) {
        callbackExecutor.execute(
                provider(),
                PaymentOperation.TRANSFER,
                context == null ? null : context.getPaymentTransactionId(),
                context == null ? null : context.getTransactionNo(),
                request,
                response,
                snapshot -> processTransferCallback(
                        context, request, snapshot),
                this::acknowledgement);
    }

    private PaymentSubTransactionResult processCollectionCallback(
            CollectionCallbackContext context,
            HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        String reference = PaymentErrorSanitizer.transactionNo(context == null ? null : context.getTransactionNo());
        String phase = "CONTEXT_VALIDATE";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CONTEXT_VALIDATE",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);

            requirePost(request);
            if (context == null) {
                throw new SuppayProtocolException(
                        "Suppay Collection Callback context is missing");
            }
            if (context.getConfig() == null) {
                throw new SuppayProtocolException(
                        "Suppay Collection Callback config is missing");
            }
            requireNonBlank(
                    context.getConfig().getSecret(),
                    "COLLECTION_CALLBACK_SECRET_MISSING");
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=CONTEXT_VALIDATE",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            phase = "CALLBACK_PARSE";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            Map<String, String> fields = new LinkedHashMap<>(
                    snapshot.requireFormSingleValueFields());
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            phase = "SIGNATURE_VERIFY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            verifySignedFields(fields, context.getConfig().getSecret());
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            phase = "FIELD_BINDING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            requireEqual(fields, "tradeResult", "1");
            requireEqual(
                    fields, "mch_id", context.getConfig().getMchId());
            requireEqual(fields, "OrderNo", context.getTransactionNo());
            required(fields, "orderDate");
            BigDecimal amount = collectionCallbackAmount(fields);
            if (context.getAmount() == null) {
                throw new SuppayProtocolException(
                        "Suppay expected Amount is missing for Provider field orderAmount");
            }
            if (amount.compareTo(context.getAmount()) != 0) {
                throw new SuppayProtocolException(
                        "Suppay Provider Amount does not match expected Amount for field orderAmount");
            }
            String providerTransactionNo = required(fields, "ptOrderNo");
            requireProviderTransactionNo(
                    context.getProviderTransactionNo(),
                    providerTransactionNo);
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            phase = "BUSINESS_APPLY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=BUSINESS_APPLY",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference);
            return subTransactions.apply(new VerifiedPaymentSubTransaction(
                    PaymentOperation.COLLECTION,
                    context.getTransactionNo(),
                    PaymentSubTransactionType.INITIAL,
                    PaymentSubTransactionOutcome.SUCCEEDED,
                    providerTransactionNo,
                    providerTransactionNo,
                    amount,
                    PaymentCompletionSource.PROVIDER,
                    null,
                    null));
        } catch (SuppayProtocolException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));

            throw new InvalidPaymentCallbackException(
                    exception.getMessage(), exception);
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private PaymentSubTransactionResult processTransferCallback(
            TransferCallbackContext context,
            HttpServletRequest request,
            ProviderCallbackRequestSnapshot snapshot)
            throws InvalidPaymentCallbackException {
        String reference = PaymentErrorSanitizer.transactionNo(context == null ? null : context.getTransactionNo());
        String phase = "CONTEXT_VALIDATE";
        try {
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CONTEXT_VALIDATE",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);

            requirePost(request);
            if (context == null) {
                throw new SuppayProtocolException(
                        "Suppay Transfer Callback context is missing");
            }
            if (context.getConfig() == null) {
                throw new SuppayProtocolException(
                        "Suppay Transfer Callback config is missing");
            }
            requireNonBlank(
                    context.getConfig().getSecret(),
                    "TRANSFER_CALLBACK_SECRET_MISSING");
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=CONTEXT_VALIDATE",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            phase = "CALLBACK_PARSE";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            Map<String, String> fields = new LinkedHashMap<>(
                    snapshot.requireFormSingleValueFields());
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=CALLBACK_PARSE",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            phase = "SIGNATURE_VERIFY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            verifyTransferCallbackSignature(
                    fields, context.getConfig().getSecret());
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=SIGNATURE_VERIFY",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            phase = "FIELD_BINDING";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            requireEqual(fields, "respCode", "SUCCESS");
            requireEqual(
                    fields, "mchId", context.getConfig().getMchId());
            requireEqual(fields, "OrderNo", context.getTransactionNo());
            required(fields, "orderDate");
            BigDecimal amount = decimal(fields, "amount");
            if (context.getAmount() == null) {
                throw new SuppayProtocolException(
                        "Suppay expected Amount is missing for Provider field amount");
            }
            if (amount.compareTo(context.getAmount()) != 0) {
                throw new SuppayProtocolException(
                        "Suppay Provider Amount does not match expected Amount for field amount");
            }
            String providerTransactionNo = required(fields, "ptOrderNo");
            requireProviderTransactionNo(
                    context.getProviderTransactionNo(),
                    providerTransactionNo);
            PaymentSubTransactionOutcome outcome = switch (required(
                    fields, "tradeResult")) {
                case "1" -> PaymentSubTransactionOutcome.SUCCEEDED;
                case "2" -> PaymentSubTransactionOutcome.FAILED;
                default -> throw new SuppayProtocolException(
                        "TRANSFER_CALLBACK_OUTCOME_INVALID");
            };
            LOGGER.debug("event=payment.callback.stage.completed provider={} operation={} transactionNo={} "
                    + "phase=FIELD_BINDING",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            phase = "BUSINESS_APPLY";
            LOGGER.debug("event=payment.callback.stage.started provider={} operation={} transactionNo={} "
                    + "phase=BUSINESS_APPLY",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference);
            return subTransactions.apply(new VerifiedPaymentSubTransaction(
                    PaymentOperation.TRANSFER,
                    context.getTransactionNo(),
                    null,
                    outcome,
                    providerTransactionNo,
                    providerTransactionNo,
                    amount,
                    PaymentCompletionSource.PROVIDER,
                    null,
                    null));
        } catch (SuppayProtocolException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));

            throw new InvalidPaymentCallbackException(
                    exception.getMessage(), exception);
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        } catch (RuntimeException exception) {
            LOGGER.error("event=payment.callback.provider.failed provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    PaymentProvider.SUPPAY, PaymentOperation.TRANSFER, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            throw exception;
        }
    }

    private void requirePost(HttpServletRequest request)
            throws SuppayProtocolException {
        if (request == null) {
            throw new SuppayProtocolException(
                    "Suppay Callback request is missing");
        }
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            throw new SuppayProtocolException(
                    "Suppay Callback HTTP method must be POST");
        }
    }

    private ProviderCallbackExecutor.Acknowledgement acknowledgement(
            ProviderCallbackLogResult result) {
        return switch (result) {
            case APPLIED, RECORDED, DUPLICATE ->
                    new ProviderCallbackExecutor.Acknowledgement(
                            200, "success");
            case INVALID -> new ProviderCallbackExecutor.Acknowledgement(
                    400, "failure");
            case CONFLICT ->
                    new ProviderCallbackExecutor.Acknowledgement(
                            409, "failure");
            case PROCESSING_FAILED ->
                    new ProviderCallbackExecutor.Acknowledgement(
                            500, "failure");
        };
    }

    private PreparedRequest prepareCollectionRequest(
            CollectionInitiationRequest request)
            throws SuppayProtocolException {
        if (request == null) {
            throw new SuppayProtocolException(
                    "Suppay Collection request is missing");
        }
        if (request.getConfig() == null) {
            throw new SuppayProtocolException(
                    "Suppay Collection config is missing");
        }
        requireSafeEndpoint(request.getConfig().getEndpoint());
        requireNonBlank(request.getConfig().getMchId(), "MCH_ID_MISSING");
        requireNonBlank(
                request.getConfig().getProviderChannelCode(),
                "PAY_CODE_MISSING");
        requireNonBlank(request.getConfig().getSecret(), "SECRET_MISSING");
        requireNonBlank(request.getTransactionNo(), "ORDER_NO_MISSING");
        String notifyUrl = callbackUrl(request.getCallbackUrl());
        if (notifyUrl.getBytes(StandardCharsets.UTF_8).length > 200) {
            throw new SuppayProtocolException("NOTIFY_URL_TOO_LONG");
        }
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mch_id", request.getConfig().getMchId());
        fields.put("notifyUrl", notifyUrl);
        fields.put("orderNo", request.getTransactionNo());
        fields.put("payCode", request.getConfig().getProviderChannelCode());
        fields.put("amount", formatCollectionAmount(request.getAmount()));
        LOGGER.debug("event=payment.initiation.step.started provider={} operation=COLLECTION transactionNo={} "
                + "phase=REQUEST_SIGN",
                provider(), PaymentErrorSanitizer.transactionNo(request.getTransactionNo()));
        fields.put("sign", signer.sign(fields, request.getConfig().getSecret()));
        String encodedBody = PaymentProviderFormCodec.encode(fields);
        PaymentTransactionDataRules.requireRequest(encodedBody);
        return new PreparedRequest(
                request.getConfig().getSecret(), encodedBody);
    }

    private PreparedRequest prepareTransferRequest(
            TransferInitiationRequest request)
            throws SuppayProtocolException {
        if (request == null) {
            throw new SuppayProtocolException(
                    "Suppay Transfer request is missing");
        }
        requireSafeEndpoint(request.getConfig().getEndpoint());
        requireNonBlank(request.getConfig().getMchId(), "MCH_ID_MISSING");
        requireNonBlank(
                request.getConfig().getProviderChannelCode(),
                "PAY_CODE_MISSING");
        requireNonBlank(request.getConfig().getSecret(), "SECRET_MISSING");
        requireNonBlank(
                request.getConfig().getCollectionSecret(),
                "COLLECTION_SECRET_MISSING");
        requireNonBlank(request.getTransactionNo(), "ORDER_NO_MISSING");
        requireNonBlank(
                request.getRecipient().getProviderBankCode(),
                "BANK_CODE_MISSING");
        requireNonBlank(
                request.getRecipient().getAccountNumber(),
                "ACCOUNT_NO_MISSING");
        requirePayeeName(request.getRecipient().getAccountHolder());
        LinkedHashMap<String, String> fields = new LinkedHashMap<>();
        fields.put("mchId", request.getConfig().getMchId());
        fields.put("orderNo", request.getTransactionNo());
        fields.put("payCode", request.getConfig().getProviderChannelCode());
        fields.put("amount", formatTransferAmount(request.getAmount()));
        fields.put("bankCode", request.getRecipient().getProviderBankCode());
        fields.put("accountNo", request.getRecipient().getAccountNumber());
        fields.put("payeeName", request.getRecipient().getAccountHolder());
        fields.put("notifyUrl", callbackUrl(request.getCallbackUrl()));
        LOGGER.debug("event=payment.initiation.step.started provider={} operation=TRANSFER transactionNo={} "
                + "phase=REQUEST_SIGN",
                provider(), PaymentErrorSanitizer.transactionNo(request.getTransactionNo()));
        fields.put("sign", signer.sign(fields, request.getConfig().getSecret()));
        String encodedBody = PaymentProviderFormCodec.encode(fields);
        PaymentTransactionDataRules.requireRequest(encodedBody);
        return new PreparedRequest(
                request.getConfig().getSecret(), encodedBody);
    }

    private PreparedQuery prepareBalanceQuery(MchBalanceQueryRequest request)
            throws SuppayProtocolException {
        Long channelId = request == null ? null : request.getPaymentChannelId();
        String phase = "REQUEST_VALIDATE";
        long started = System.nanoTime();
        try {
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            if (request == null) {
                throw new SuppayProtocolException(
                        "Suppay Mch Balance Query request is missing");
            }
            if (request.getConfig() == null) {
                throw new SuppayProtocolException(
                        "Suppay Mch Balance Query config is missing");
            }
            requireSafeEndpoint(request.getConfig().getEndpoint());
            requireNonBlank(request.getConfig().getMchId(), "MCH_ID_MISSING");
            requireNonBlank(request.getConfig().getSecret(), "SECRET_MISSING");
            LinkedHashMap<String, String> fields = new LinkedHashMap<>();
            fields.put("mch_id", request.getConfig().getMchId());
            fields.put("querydate", DATE_FORMATTER.format(clock.instant()));
            phase = "REQUEST_SIGN";
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            fields.put("sign", signer.sign(fields, request.getConfig().getSecret()));
            phase = "REQUEST_ENCODE";
            LOGGER.debug("event=payment.query.step provider={} queryType=MCH_BALANCE paymentChannelId={} phase={}", provider(), channelId, phase);
            String encodedBody = PaymentProviderFormCodec.encode(fields);
            PaymentTransactionDataRules.requireRequest(encodedBody);
            return new PreparedQuery(
                    request.getConfig().getMchId(),
                    request.getConfig().getEndpoint(),
                    request.getConfig().getSecret(),
                    encodedBody);
        } catch (SuppayProtocolException | RuntimeException exception) {
            logBalanceQueryFailure(channelId, phase, started, exception);
            throw exception;
        }
    }

    private void requireSuccessfulQueryResponse(ProviderHttpResponse response)
            throws SuppayProtocolException {
        if (response == null) {
            throw new SuppayProtocolException(
                    "Suppay Provider HTTP response is missing");
        }
        if (response.getBody() == null) {
            throw new SuppayProtocolException(
                    "Suppay Provider HTTP response body is missing");
        }
        if (response.getStatusCode() < 200
                || response.getStatusCode() >= 300) {
            throw new SuppayProtocolException(
                    "Suppay Provider HTTP status is not successful: " + response.getStatusCode());
        }
    }

    private LinkedHashMap<String, String> parseJson(
            ProviderHttpResponse response) throws SuppayProtocolException {
        if (response == null) {
            throw new SuppayProtocolException(
                    "Suppay Provider HTTP response is missing");
        }
        if (response.getBody() == null) {
            throw new SuppayProtocolException(
                    "Suppay Provider HTTP response body is missing");
        }
        if (response.getBody().isEmpty()) {
            throw new SuppayProtocolException(
                    "Suppay Provider HTTP response body is empty");
        }
        try {
            Map<String, Object> raw = objectMapper.readerFor(JSON_MAP)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .readValue(response.getBody());
            if (raw == null) {
                throw new SuppayProtocolException(
                        "Suppay Provider response JSON structure is invalid");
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
                    throw new SuppayProtocolException(
                            "Suppay Provider response JSON structure is invalid");
                }
            }
            return fields;
        } catch (SuppayProtocolException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new SuppayProtocolException(
                    "Suppay Provider response JSON structure is invalid",
                    exception);
        }
    }

    private void verifySignedFields(
            Map<String, String> fields,
            String secret) throws SuppayProtocolException {
        verifySignedFields(fields, secret, Set.of());
    }

    private void verifySignedFields(
            Map<String, String> fields,
            String secret,
            Set<String> includedEmptyFields) throws SuppayProtocolException {
        if (fields.containsKey("sign_type")
                || fields.containsKey("signType")) {
            throw new SuppayProtocolException("SIGNATURE_TYPE_UNEXPECTED");
        }
        String signature = required(fields, "sign");
        if (!signer.verify(
                fields, secret, signature, includedEmptyFields)) {
            throw new SuppayProtocolException("SIGNATURE_INVALID");
        }
    }

    private void verifyTransferCallbackSignature(
            Map<String, String> fields,
            String secret) throws SuppayProtocolException {
        if (fields.containsKey("sign_type")
                || fields.containsKey("signType")) {
            throw new SuppayProtocolException("SIGNATURE_TYPE_UNEXPECTED");
        }
        String signature = required(fields, "sign");
        LinkedHashMap<String, String> signedFields =
                new LinkedHashMap<>(fields);
        signedFields.remove("message");
        if (!signer.verify(signedFields, secret, signature)) {
            throw new SuppayProtocolException("SIGNATURE_INVALID");
        }
    }

    private void validateCollectionResponseBinding(
            Map<String, String> fields,
            CollectionInitiationRequest request)
            throws SuppayProtocolException {
        requireEqual(fields, "mch_id", request.getConfig().getMchId());
        requireEqual(fields, "orderNo", request.getTransactionNo());
        requireEqual(
                fields,
                "payCode",
                request.getConfig().getProviderChannelCode());
        requireAmount(fields, "amount", request.getAmount());
        required(fields, "orderDate");
    }

    private void validateTransferResponseBinding(
            Map<String, String> fields,
            TransferInitiationRequest request)
            throws SuppayProtocolException {
        requireEqual(fields, "mchId", request.getConfig().getMchId());
        requireEqual(fields, "orderNo", request.getTransactionNo());
        requireEqual(
                fields,
                "payCode",
                request.getConfig().getProviderChannelCode());
        requireAmount(fields, "amount", request.getAmount());
    }

    private void requireSafeEndpoint(URI endpoint)
            throws SuppayProtocolException {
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
            throw new SuppayProtocolException("PAYMENT_ENDPOINT_INVALID");
        }
    }

    private boolean isLoopbackHost(String host) {
        return "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "[::1]".equals(host)
                || "::1".equals(host);
    }

    private String callbackUrl(URI value) throws SuppayProtocolException {
        String scheme = value == null ? null : value.getScheme();
        if (value == null
                || !value.isAbsolute()
                || value.getHost() == null
                || value.getRawUserInfo() != null
                || !("http".equalsIgnoreCase(scheme)
                || "https".equalsIgnoreCase(scheme))) {
            throw new SuppayProtocolException("CALLBACK_URL_INVALID");
        }
        return value.toString();
    }

    private String formatCollectionAmount(BigDecimal value)
            throws SuppayProtocolException {
        if (value == null || value.signum() <= 0 || value.precision() - value.scale() > 17) {
            throw new SuppayProtocolException("PAYMENT_AMOUNT_INVALID");
        }
        try {
            return DecimalUtils.toTrimmedString(value, 2);
        } catch (ArithmeticException exception) {
            throw new SuppayProtocolException(
                    "PAYMENT_AMOUNT_PRECISION_INVALID", exception);
        }
    }

    private String formatTransferAmount(BigDecimal value)
            throws SuppayProtocolException {
        if (!(value != null && value.signum() > 0 && DecimalUtils.hasAtMostDecimalPlaces(value, 0))) {
            throw new SuppayProtocolException(
                    "PAYMENT_TRANSFER_AMOUNT_NOT_INTEGER");
        }
        return DecimalUtils.format(value, 0).toPlainString();
    }

    private void requirePayeeName(String value)
            throws SuppayProtocolException {
        if (value == null
                || !PAYEE_NAME.matcher(value).matches()
                || value.replace(" ", "").length() < 6) {
            throw new SuppayProtocolException("PAYEE_NAME_INVALID");
        }
    }

    private void requireAmount(
            Map<String, String> fields,
            String name,
            BigDecimal expected) throws SuppayProtocolException {
        BigDecimal actual;
        try {
            actual = new BigDecimal(required(fields, name));
        } catch (NumberFormatException exception) {
            throw new SuppayProtocolException(
                    "PROVIDER_AMOUNT_INVALID_" + name, exception);
        }
        if (expected == null) {
            throw new SuppayProtocolException(
                    "Suppay expected Amount is missing for Provider field "
                            + name);
        }
        if (actual.compareTo(expected) != 0) {
            throw new SuppayProtocolException(
                    "Suppay Provider Amount does not match expected Amount for field "
                            + name);
        }
    }

    private BigDecimal decimal(Map<String, String> fields, String name)
            throws SuppayProtocolException {
        try {
            return new BigDecimal(required(fields, name));
        } catch (NumberFormatException exception) {
            throw new SuppayProtocolException(
                    "PROVIDER_AMOUNT_INVALID_" + name, exception);
        }
    }

    /**
     * 在原始报文验签通过后解析协议允许的千分位金额。
     * <p>先检查分组格式再移除逗号，不能在验签前改写签名输入，也不能把任意逗号删除视为有效金额。</p>
     */
    private BigDecimal collectionCallbackAmount(
            Map<String, String> fields) throws SuppayProtocolException {
        String value = required(fields, "orderAmount");
        if (!CALLBACK_AMOUNT.matcher(value).matches()) {
            throw new SuppayProtocolException(
                    "PROVIDER_AMOUNT_INVALID_orderAmount");
        }
        return new BigDecimal(value.replace(",", ""));
    }

    private void requireEqual(
            Map<String, String> fields,
            String name,
            String expected) throws SuppayProtocolException {
        if (!Objects.equals(expected, required(fields, name))) {
            throw new SuppayProtocolException(
                    "PROVIDER_FIELD_MISMATCH_" + name);
        }
    }

    private void requireProviderTransactionNo(
            String expected,
            String actual) throws SuppayProtocolException {
        if (expected != null && !expected.equals(actual)) {
            throw new SuppayProtocolException(
                    "PROVIDER_TRANSACTION_NUMBER_MISMATCH");
        }
    }

    private String required(Map<String, String> fields, String name)
            throws SuppayProtocolException {
        String value = fields == null ? null : fields.get(name);
        if (value == null || value.isBlank()) {
            throw new SuppayProtocolException(
                    "REQUIRED_PROVIDER_FIELD_MISSING_" + name);
        }
        return value;
    }

    private void requireNonBlank(String value, String diagnostic)
            throws SuppayProtocolException {
        if (value == null || value.isBlank()) {
            throw new SuppayProtocolException(diagnostic);
        }
    }

    private URI checkoutUrl(String value) throws SuppayProtocolException {
        try {
            URI uri = URI.create(value);
            if (!uri.isAbsolute()
                    || !"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null
                    || uri.getRawUserInfo() != null) {
                throw new SuppayProtocolException("CHECKOUT_URL_INVALID");
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            throw new SuppayProtocolException(
                    "CHECKOUT_URL_INVALID", exception);
        }
    }

    /** Suppay 发起请求完成签名及表单编码后的单次执行资料。 */
    @Value
    private static class PreparedRequest {
        /** 签署本次请求时使用的对应操作密钥；敏感值。 */
        String secret;
        /** 已经签名并通过大小检查的表单编码请求正文。 */
        String encodedBody;
    }

    /** Suppay 商户余额查询准备完成后的绑定、传输和验签资料。 */
    @Value
    private static class PreparedQuery {
        /** 本次余额查询绑定的商户 ID。 */
        String mchId;
        /** 本次余额查询使用的当前通道查询地址。 */
        URI endpoint;
        /** 本次查询签名及响应验签密钥；敏感值。 */
        String secret;
        /** 已经签名、编码并通过大小检查的查询请求正文。 */
        String encodedBody;
    }

    /** Suppay 请求准备、响应解析或协议事实校验失败的内部异常。 */
    private static final class SuppayProtocolException extends Exception {
        private SuppayProtocolException(String message) {
            super(message);
        }

        private SuppayProtocolException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
