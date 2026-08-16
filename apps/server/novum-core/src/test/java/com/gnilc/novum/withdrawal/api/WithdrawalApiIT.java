package com.gnilc.novum.withdrawal.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.novum.admin.support.AdminApiTestConfiguration;
import com.gnilc.novum.admin.support.AdminApiTestSupport;
import com.gnilc.novum.support.SystemContainerContextInitializer;
import com.gnilc.novum.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

/** Customer Withdrawal hold 与 Admin review 主流程 API 集成测试。 */
@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class WithdrawalApiIT extends AdminApiTestSupport {
    private static final String CUSTOMER_PHONE = "8031234567";
    private static final String PAYMENT_PASSWORD = "123456";

    @Autowired private JdbcTemplate jdbc;

    private String customerToken;
    private String bankCode;
    private Long customerId;
    private Long accountId;

    @BeforeEach
    void configureCustomerAndAccount() {
        customerToken = loginCustomer(CUSTOMER_PHONE, "Strong#123");
        customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = ?",
                Long.class,
                CUSTOMER_PHONE);
        jdbc.update("UPDATE nv_customer SET balance = 2000.00 WHERE id = ?", customerId);
        jdbc.update("""
                UPDATE nv_setting
                   SET value = CASE name
                       WHEN 'WITHDRAWAL_FEE_RATE' THEN '1.00'
                       WHEN 'WITHDRAWAL_PROCESSING_START_TIME' THEN '00:00'
                       WHEN 'WITHDRAWAL_PROCESSING_END_TIME' THEN '23:59'
                       ELSE value
                   END
                 WHERE name IN (
                     'WITHDRAWAL_FEE_RATE',
                     'WITHDRAWAL_PROCESSING_START_TIME',
                     'WITHDRAWAL_PROCESSING_END_TIME'
                 )
                """);
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("newPassword", PAYMENT_PASSWORD))
                .post("/api/customer/payment-password/update")
                .then().statusCode(200).body("code", equalTo(0));

        bankCode = given().header("Authorization", bearer(customerToken))
                .post("/api/withdrawal-bank/enabled")
                .then().statusCode(200)
                .body("data.size()", org.hamcrest.Matchers.greaterThan(0))
                .extract().path("data[0].code");
        Object accountIdValue = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "holder", "API Customer",
                        "accountNumber", "1000000099",
                        "bankCode", bankCode,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/create")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .extract().path("data");
        accountId = Long.valueOf(accountIdValue.toString());
    }

    @Test
    void duplicateWithdrawalAccountUsesTheValidationErrorEnvelope() {
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "holder", "API Customer",
                        "accountNumber", "1000000099",
                        "bankCode", bankCode,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/create")
                .then().statusCode(200)
                .body("code", equalTo(10001))
                .body("error", equalTo("Withdrawal Account already exists."));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_withdrawal_account "
                        + "WHERE bank_code = ? AND account_number = ? AND del = 0",
                Integer.class,
                bankCode,
                "1000000099")).isEqualTo(1);
    }

    @Test
    void withdrawalMovesFromHoldThroughApprovalToPaidWithoutReleasingBalance() {
        given().header("Authorization", bearer(customerToken))
                .post("/api/withdrawal/config")
                .then().statusCode(200)
                .body("data.feeRate", equalTo("1.00"))
                .body("data.amounts[0]", equalTo("1000.00"));

        Long withdrawalId = submitWithdrawal();
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE customer_id = ? "
                        + "AND type = 'WITHDRAWAL_HOLD' AND ref = ?",
                Integer.class,
                customerId,
                withdrawalId.toString())).isEqualTo(1);

        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/approve/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("remark", "Bank transfer confirmed"))
                .post("/api/withdrawal-admin/remark/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/paid/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/withdrawal/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].id", equalTo(withdrawalId.toString()))
                .body("data.list[0].amount", equalTo("1000.00"))
                .body("data.list[0].fee", equalTo("10.00"))
                .body("data.list[0].netAmount", equalTo("990.00"))
                .body("data.list[0].status", equalTo("PAID"))
                .body("data.list[0].adminRemark", nullValue());

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("status", "PAID"))
                .post("/api/withdrawal-admin/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].customerId", equalTo(customerId.toString()))
                .body("data.list[0].accountNumber", equalTo("1000000099"))
                .body("data.list[0].adminRemark", equalTo("Bank transfer confirmed"));
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject(
                "SELECT withdraw_total FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId)).isEqualByComparingTo("1000.00");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/paid/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(10002));
        assertThat(jdbc.queryForObject(
                "SELECT withdraw_total FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId)).isEqualByComparingTo("1000.00");
    }

    @Test
    void rejectionReleasesTheHoldOnceAndCustomerQueriesRemainSessionIsolated() {
        Long withdrawalId = submitWithdrawal();
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("reason", " Noncanonical reason"))
                .post("/api/withdrawal-admin/reject/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(10001));
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("reason", "Account could not receive funds"))
                .post("/api/withdrawal-admin/reject/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE customer_id = ? "
                        + "AND ref = ? ORDER BY id",
                String.class,
                customerId,
                withdrawalId.toString()))
                .containsExactly("WITHDRAWAL_HOLD", "WITHDRAWAL_RELEASE");

        register("8051000020", "123456");
        String otherToken = loginCustomer("8051000020", "Strong#456");
        given().header("Authorization", bearer(otherToken))
                .post("/api/withdrawal/info/{id}", withdrawalId)
                .then().statusCode(200)
                .body("code", equalTo(10002));
    }

    private Long submitWithdrawal() {
        Response response = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "accountId", accountId,
                        "amount", "1000.00",
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("PENDING"))
                .body("data.amount", equalTo("1000.00"))
                .body("data.fee", equalTo("10.00"))
                .body("data.netAmount", equalTo("990.00"))
                .extract().response();
        Object withdrawalId = response.path("data.id");
        return Long.valueOf(withdrawalId.toString());
    }

    private BigDecimal customerBalance() {
        return jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId);
    }

    private void register(String phone, String invitationCode) {
        given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", "Strong#456",
                        "invitationCode", invitationCode))
                .post("/api/customer/register")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private String loginCustomer(String phone, String password) {
        return given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", password))
                .post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.accessToken");
    }
}
