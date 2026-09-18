package com.gnilc.fission.payment.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import static io.restassured.RestAssured.given;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
/** 验证银行身份合并及 Provider 路由导入的原子性，既有银行展示信息不被导入行覆盖。 */
class PaymentBankApiIT extends AdminApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void grantPaymentBankImportCapability() {
        grantDefaultAdminRoles(jdbc, "finance:payment-bank:manage");
    }

    @Test
    void importMergesBySymbolAndPreservesExistingBankPresentation() {
        TokenPair admin = loginAsDefaultAdmin();
        String invalidBatch = """
                {
                  "provider":"suppay",
                  "banks":[
                    {"name":"Access Bank","bankCode":"044"},
                    {"name":"","bankCode":"011"}
                  ]
                }
                """;

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(invalidBatch)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("code", equalTo(10001))
                .body("message", equalTo(
                        "Enter a valid Bank Name for import row 2."));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_bank", Integer.class))
                .isZero();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "provider":"suppay",
                          "banks":[
                            {"name":"Patrick   Gold","bankCode":"044"},
                            {"name":"PATRICK GOLD","bankCode":"044"},
                            {"name":"First Bank","bankCode":"011"}
                          ]
                        }
                        """)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.createdCount", equalTo(2))
                .body("data.mergedCount", equalTo(0))
                .body("data.unchangedCount", equalTo(0));
        jdbc.update("""
                UPDATE nv_payment_bank
                   SET enabled = 0
                 WHERE symbol = 'PATRICKGOLD'
                """);

        String nekPayBatch = """
                {
                  "provider":"nekpay",
                  "banks":[
                    {"name":"patrick gold","bankCode":"NGR044"},
                    {"name":"First Bank","bankCode":"NGR011"}
                  ]
                }
                """;
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(nekPayBatch)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("data.createdCount", equalTo(0))
                .body("data.mergedCount", equalTo(2))
                .body("data.unchangedCount", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(nekPayBatch)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("data.createdCount", equalTo(0))
                .body("data.mergedCount", equalTo(0))
                .body("data.unchangedCount", equalTo(2));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"currentPage":1,"pageSize":1,"name":"Patrick"}
                        """)
                .post("/api/payment-bank/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].name", equalTo("Patrick   Gold"))
                .body("data.list[0].enabled", equalTo(false))
                .body("data.list[0].providerBankCodes"
                                + ".find { it.provider == 'suppay' }"
                                + ".bankCode",
                        equalTo("044"))
                .body("data.list[0].providerBankCodes"
                                + ".find { it.provider == 'nekpay' }"
                                + ".bankCode",
                        equalTo("NGR044"));
    }

    @Test
    void importRejectsConflictingCodesAtomically() {
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "provider":"suppay",
                          "banks":[
                            {"name":"Patrick Gold","bankCode":"044"},
                            {"name":"PATRICK   GOLD","bankCode":"999"}
                          ]
                        }
                        """)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("code", equalTo(10001))
                .body("message", equalTo(
                        "Payment Bank Import row 2 conflicts with another Bank Name mapping."));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_bank", Integer.class))
                .isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_provider_bank_code",
                Integer.class)).isZero();
    }
}
