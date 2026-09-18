package com.gnilc.fission.payment.strategy.initiation;

import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 验证请求先审计、响应先保存的外呼时序，并区分协议不确定结果与原样传播的系统失败。 */
class ProviderInitiationExchangeTest {
    private static final String TRANSACTION_NO =
            "PT20260825010203000000000";
    private static final URI ENDPOINT =
            URI.create("https://provider.test/initiate");
    private static final String REQUEST_DATA = "amount=10&sign=abc";

    private PaymentLogCapture logs;

    @BeforeEach
    void captureLogs() {
        logs = new PaymentLogCapture(Level.INFO);
    }

    @AfterEach
    void restoreLogs() {
        logs.close();
    }

    /** 顺序断言保护请求先于外呼、响应保存先于返回；只验证最终返回值不足以保护审计契约。 */
    @Test
    void successfulExchangeAuditsRequestBeforeIoAndResponseBeforeReturn()
            throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        ProviderHttpResponse response = ProviderHttpResponse.fromBytes(
                200,
                "{\"code\":\"SUCCESS\"}"
                        .getBytes(StandardCharsets.UTF_8),
                "application/json");
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA))
                .thenReturn(response);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        ProviderHttpResponse result = exchange.execute(
                PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, TRANSACTION_NO, ENDPOINT, REQUEST_DATA);

        assertThat(result).isSameAs(response);
        assertThat(logs.messages(Level.INFO)).anySatisfy(message -> assertThat(message)
                .contains("event=payment.http.started", "provider=NEKPAY", "operation=COLLECTION", TRANSACTION_NO));
        assertThat(logs.messages(Level.INFO)).anySatisfy(message -> assertThat(message)
                .contains("event=payment.http.completed", "httpStatus=200", "responseSha256=", "elapsedMs="));
        assertThat(logs.messages()).doesNotContain(REQUEST_DATA, response.getBody());
        InOrder order = inOrder(recorder, httpClient);
        order.verify(recorder).recordRequest(TRANSACTION_NO, REQUEST_DATA);
        order.verify(httpClient).postForm(ENDPOINT, REQUEST_DATA);
        order.verify(recorder).recordResponse(
                TRANSACTION_NO, response.getBody());
    }

    /** 请求保存失败必须原样传播同一个系统异常，且不发生 Provider I/O。 */
    @Test
    void requestAuditFailurePreventsProviderIo() {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        IllegalStateException failure =
                new IllegalStateException("database unavailable");
        doThrow(failure).when(recorder)
                .recordRequest(TRANSACTION_NO, REQUEST_DATA);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isSameAs(failure);

        verifyNoInteractions(httpClient);
        assertThat(logs.messages(Level.ERROR)).anySatisfy(message -> assertThat(message)
                .contains("phase=REQUEST_SAVE", "database unavailable", TRANSACTION_NO));
        assertThat(logs.messages()).doesNotContain("event=payment.http.started");
    }

    @Test
    void nonSuccessfulHttpResponseIsAuditedBeforeBecomingUncertain()
            throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        ProviderHttpResponse response = ProviderHttpResponse.fromBytes(
                503,
                "temporarily unavailable".getBytes(StandardCharsets.UTF_8),
                "text/plain");
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA))
                .thenReturn(response);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage(
                        "Provider initiation HTTP status is not successful: 503");

        verify(recorder).recordResponse(
                TRANSACTION_NO, response.getBody());
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("phase=HTTP_STATUS_CHECK", "httpStatus=503", TRANSACTION_NO));
        assertThat(logs.messages()).doesNotContain(response.getBody());
    }

    @Test
    void transportFailureIsUncertainAfterRequestAudit() throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA)).thenThrow(
                new PaymentProviderTransportException(
                        "transport unavailable"));
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage("INITIATION_TRANSPORT_FAILURE");

        assertThat(logs.messages(Level.ERROR)).anySatisfy(message -> assertThat(message)
                .contains("event=payment.http.failed", "phase=HTTP_EXCHANGE", "transport unavailable", TRANSACTION_NO));
        verify(recorder).recordRequest(TRANSACTION_NO, REQUEST_DATA);
        verify(recorder, never()).recordResponse(anyString(), anyString());
    }

    @Test
    void missingResponseIsDistinguishedFromAMissingBody() throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA)).thenReturn(null);
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage("Provider initiation HTTP response is missing");

        verify(recorder, never()).recordResponse(anyString(), anyString());
    }

    @Test
    void missingResponseBodyIsUncertainAndCannotBeAudited() throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        PaymentInitiationRecorder recorder =
                mock(PaymentInitiationRecorder.class);
        when(httpClient.postForm(ENDPOINT, REQUEST_DATA)).thenReturn(
                ProviderHttpResponse.fromBytes(
                        200, null, "application/json"));
        ProviderInitiationExchange exchange =
                new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.execute(
                PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage(
                        "Provider initiation HTTP response body is missing");

        verify(recorder, never()).recordResponse(anyString(), anyString());
    }
    /** 外呼成功后保存响应失败仍是原系统异常；不能因 HTTP 成功伪造业务受理，也不能吞掉存储失败。 */
    @Test
    void responseSaveFailureIsVisibleAfterHttpSuccessWithoutChangingTheThrownFailure() throws Exception {
        var httpClient = mock(PaymentProviderHttpClient.class);
        var recorder = mock(PaymentInitiationRecorder.class);
        var response = ProviderHttpResponse.fromBytes(200,
                "{\"secret\":\"response-secret\"}".getBytes(StandardCharsets.UTF_8), "application/json");
        when(httpClient.postJson(ENDPOINT, REQUEST_DATA)).thenReturn(response);
        var failure = new IllegalStateException("database unavailable accountNo=private-account");
        doThrow(failure).when(recorder).recordResponse(TRANSACTION_NO, response.getBody());
        var exchange = new ProviderInitiationExchange(httpClient, recorder);

        assertThatThrownBy(() -> exchange.executeJson(
                PaymentProvider.SHPAY, PaymentOperation.TRANSFER, TRANSACTION_NO, ENDPOINT, REQUEST_DATA))
                .isSameAs(failure);

        assertThat(logs.messages(Level.ERROR)).anySatisfy(message -> assertThat(message)
                .contains("provider=SHPAY", "operation=TRANSFER", "phase=RESPONSE_SAVE", "database unavailable"));
        assertThat(logs.messages()).contains("httpStatus=200")
                .doesNotContain("response-secret", "private-account", "outcome=ACCEPTED");
    }

    @Test
    void debugStepsDoNotExposeRequestOrEndpointCredentials() throws Exception {
        logs.close();
        logs = new PaymentLogCapture(Level.DEBUG);
        var httpClient = mock(PaymentProviderHttpClient.class);
        var recorder = mock(PaymentInitiationRecorder.class);
        var endpoint = URI.create("https://user:password@provider.test/initiate?token=private-token");
        String body = "accountName=PrivateCustomer&sign=private-sign&secret=private-secret";
        when(httpClient.postForm(endpoint, body)).thenReturn(ProviderHttpResponse.fromBytes(
                200, "{\"accountNo\":\"private-account\"}".getBytes(StandardCharsets.UTF_8), "application/json"));

        new ProviderInitiationExchange(httpClient, recorder).execute(
                PaymentProvider.SUPPAY, PaymentOperation.COLLECTION, TRANSACTION_NO, endpoint, body);

        assertThat(logs.messages()).contains("event=payment.request.saved", "event=payment.response.saved",
                        "endpoint=https://provider.test/initiate", "requestBytes=")
                .doesNotContain("PrivateCustomer", "private-sign", "private-secret", "private-account",
                        "password", "private-token", "invocationId");
    }

}
