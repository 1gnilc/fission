package com.gnilc.fission.payment.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class PaymentBankApiIT extends AdminApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void importIsAtomicAndMergesTagsWithoutOverwritingExistingBankFields() {
        TokenPair admin = loginAsDefaultAdmin();
        String invalidBatch = """
                {
                  "channelTags":["3","1"],
                  "banks":[
                    {"name":"Access Bank","bankCode":"NGR044"},
                    {"name":"","bankCode":"NGR045"}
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
                        "Payment Bank Import row 2 (Bank Code: NGR045) is invalid."));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_bank", Integer.class))
                .isZero();

        String firstBatch = """
                {
                  "channelTags":["3","1","3"],
                  "banks":[
                    {"name":"Access Bank","bankCode":"NGR044"},
                    {"name":"Ignored duplicate name","bankCode":"NGR044"},
                    {"name":"First Bank","bankCode":"NGR045"}
                  ]
                }
                """;
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(firstBatch)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.createdCount", equalTo(2))
                .body("data.mergedCount", equalTo(0))
                .body("data.unchangedCount", equalTo(0));
        jdbc.update("""
                UPDATE nv_payment_bank
                   SET enabled = 0
                 WHERE bank_code = 'NGR044'
                """);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "channelTags":["5","1"],
                          "banks":[
                            {"name":"Renamed by provider","bankCode":"NGR044"},
                            {"name":"First Bank","bankCode":"NGR045"}
                          ]
                        }
                        """)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("data.createdCount", equalTo(0))
                .body("data.mergedCount", equalTo(2))
                .body("data.unchangedCount", equalTo(0));

        assertThat(jdbc.queryForMap("""
                SELECT name, channel_tags, enabled
                  FROM nv_payment_bank
                 WHERE bank_code = 'NGR044'
                """))
                .containsEntry("name", "Access Bank")
                .containsEntry("channel_tags", "1,3,5")
                .containsEntry("enabled", false);
    }
}
