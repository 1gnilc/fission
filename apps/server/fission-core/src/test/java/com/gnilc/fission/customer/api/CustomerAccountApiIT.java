package com.gnilc.fission.customer.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.common.ip2.Ip2LocationService;
import com.gnilc.fission.customer.support.CustomerApiTestConfiguration;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import com.gnilc.test.api.ApiTestSupport;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import lombok.Data;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ContextConfiguration;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ApiTest
@Import({CustomerApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class CustomerAccountApiIT extends ApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private Ip2LocationService ip2LocationService;

    /** 首次设置和后续修改支付密码使用一份 Customer 级凭据。 */
    @Test
    void paymentPasswordCanBeSetWithoutCurrentValueThenChangedWithCurrentValue() {
        TokenPair pair = login("Strong#123");

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("newPassword", "123456"))
                .post("/api/customer/payment-password/update")
                .then().statusCode(200).body("code", equalTo(0));

        String firstHash = paymentPasswordHash();
        assertThat(new BCryptPasswordEncoder().matches("123456", firstHash)).isTrue();
        given().header("Authorization", bearer(pair.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(200)
                .body("data.paymentPasswordSet", equalTo(true))
                .body("data.paymentPassword", nullValue());

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPassword", "000000", "newPassword", "654321"))
                .post("/api/customer/payment-password/update")
                .then().statusCode(200)
                .body("error", equalTo("Current payment password is incorrect."));
        assertThat(paymentPasswordHash()).isEqualTo(firstHash);

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPassword", "123456", "newPassword", "654321"))
                .post("/api/customer/payment-password/update")
                .then().statusCode(200).body("code", equalTo(0));

        String secondHash = paymentPasswordHash();
        assertThat(secondHash).isNotEqualTo(firstHash);
        assertThat(new BCryptPasswordEncoder().matches("654321", secondHash)).isTrue();
        given().header("Authorization", bearer(pair.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(200).body("code", equalTo(0));
    }

    /** 支付密码必须精确包含六位 ASCII 数字且不做字符串处理。 */
    @Test
    void paymentPasswordRejectsNonSixDigitAndWhitespaceValues() {
        TokenPair pair = login("Strong#123");

        for (String paymentPassword : new String[]{"12345", "1234567", " 123456", "12345a"}) {
            given().header("Authorization", bearer(pair.getAccessToken()))
                    .contentType(ContentType.JSON)
                    .body(Map.of("newPassword", paymentPassword))
                    .post("/api/customer/payment-password/update")
                    .then().statusCode(200)
                    .body("error", equalTo("Payment password must contain exactly six digits."));
        }

        assertThat(paymentPasswordHash()).isNull();
    }

    @Test
    void profilePersistsValidatedValuesUnchangedAndSupportsNullClearing() {
        jdbc.update("""
                INSERT INTO sys_image (
                    del, create_time, object_key, content_type, content_length, status
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'images/customer-ready.webp',
                    'image/webp', 128, 'READY'
                )
                """);
        TokenPair pair = login("Strong#123");

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "nickname": "Profile Customer",
                          "avatarObjectKey": "images/customer-ready.webp",
                          "email": "profile@example.test"
                        }
                        """)
                .post("/api/customer/profile/update")
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Authorization", bearer(pair.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(200)
                .body("data.dialCode", equalTo("234"))
                .body("data.phone", equalTo("8031234567"))
                .body("data.nickname", equalTo("Profile Customer"))
                .body("data.avatarObjectKey", equalTo("images/customer-ready.webp"))
                .body("data.avatarUrl", equalTo("https://images.example.test/images/customer-ready.webp"))
                .body("data.email", equalTo("profile@example.test"))
                .body("data.password", nullValue());

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"nickname":"Profile Customer","avatarObjectKey":null,"email":null}
                        """)
                .post("/api/customer/profile/update")
                .then().statusCode(200);

        Map<String, Object> profile = jdbc.queryForMap("""
                SELECT nickname, avatar, email, dial_code, phone, status, balance
                  FROM nv_customer
                 WHERE phone = '8031234567'
                """);
        assertThat(profile)
                .containsEntry("nickname", "Profile Customer")
                .containsEntry("dial_code", "234")
                .containsEntry("phone", "8031234567")
                .containsEntry("status", true);
        assertThat(profile.get("avatar")).isNull();
        assertThat(profile.get("email")).isNull();
    }

    @Test
    void profileRejectsInvalidNicknameEmailAndNonReadyManagedImages() {
        jdbc.update("""
                INSERT INTO sys_image (
                    del, create_time, object_key, content_type, content_length,
                    status, expires_at
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'images/customer-pending.webp',
                    'image/webp', 128, 'PENDING', UTC_TIMESTAMP(6) + INTERVAL 1 HOUR
                )
                """);
        TokenPair pair = login("Strong#123");

        updateProfile(pair, " ", null, null)
                .body("code", equalTo(10001));
        updateProfile(pair, " Customer ", null, null)
                .body("code", equalTo(10001));
        updateProfile(pair, "Customer", " images/customer-pending.webp ", null)
                .body("code", equalTo(10002))
                .body("error", equalTo("Avatar must reference a ready Managed Image."));
        updateProfile(pair, "Customer", null, " profile@example.test ")
                .body("code", equalTo(10001));
        updateProfile(pair, "Customer", null, "not-an-email")
                .body("code", equalTo(10001));
        updateProfile(pair, "Customer", null, ".customer@example.test")
                .body("code", equalTo(10001));
        updateProfile(pair, "Customer", null, "customer..name@example.test")
                .body("code", equalTo(10001));
        updateProfile(pair, "Customer", "images/customer-pending.webp", null)
                .body("code", equalTo(10002))
                .body("error", equalTo("Avatar must reference a ready Managed Image."));
    }

    @Test
    void passwordChangeVerifiesCurrentPasswordRehashesAndKeepsEverySession() {
        TokenPair first = login("Strong#123");
        TokenPair second = login("Strong#123");
        String previousHash = passwordHash();

        given().header("Authorization", bearer(first.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"currentPassword":"wrong","newPassword":"Strong#123"}
                        """)
                .post("/api/customer/password/update")
                .then().statusCode(200)
                .body("code", equalTo(10001))
                .body("data", nullValue());

        given().header("Authorization", bearer(first.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"currentPassword":"Strong#123","newPassword":"Strong#123"}
                        """)
                .post("/api/customer/password/update")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data", nullValue())
                .body("currentPassword", nullValue())
                .body("newPassword", nullValue());

        String currentHash = passwordHash();
        assertThat(currentHash).isNotEqualTo(previousHash);
        assertThat(new BCryptPasswordEncoder().matches("Strong#123", currentHash)).isTrue();
        for (TokenPair pair : new TokenPair[]{first, second}) {
            given().header("Authorization", bearer(pair.getAccessToken()))
                    .get("/api/customer/user-info")
                    .then().statusCode(200)
                    .body("code", equalTo(0));
            given().header("X-Refresh-Token", pair.getRefreshToken())
                    .post("/api/customer/refresh")
                    .then().statusCode(200)
                    .body("code", equalTo(0));
        }
    }

    @Test
    void userInformationMaintainsSharedSlidingPresenceAndTransitionNetworkOnly() {
        clearInvocations(ip2LocationService);
        TokenPair first = login("Strong#123");
        TokenPair second = login("Strong#123");
        Long customerId = customerId();
        String key = "customer:online:" + customerId;

        given().header("Authorization", bearer(first.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(200);

        assertThat(redis.opsForValue().get(key)).isEqualTo(customerId.toString());
        assertThat(redis.getExpire(key)).isBetween(850L, 900L);
        assertThat(jdbc.queryForMap("""
                SELECT active_ip, active_country_code, active_region, active_city
                  FROM nv_customer WHERE id = ?
                """, customerId))
                .containsEntry("active_ip", "203.0.113.7")
                .containsEntry("active_country_code", "NG")
                .containsEntry("active_region", "Lagos")
                .containsEntry("active_city", "Lagos");

        jdbc.update("""
                UPDATE nv_customer
                   SET active_ip = '198.51.100.10', active_region = 'Renewal sentinel'
                 WHERE id = ?
                """, customerId);
        redis.expire(key, Duration.ofSeconds(10));
        given().header("Authorization", bearer(second.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(200);

        assertThat(redis.getExpire(key)).isBetween(850L, 900L);
        assertThat(jdbc.queryForObject(
                "SELECT active_ip FROM nv_customer WHERE id = ?",
                String.class,
                customerId)).isEqualTo("198.51.100.10");
        verify(ip2LocationService).getLocation();

        given().header("X-Refresh-Token", first.getRefreshToken())
                .post("/api/customer/logout")
                .then().statusCode(200);
        assertThat(redis.hasKey(key)).isTrue();

        redis.delete(key);
        given().header("Authorization", bearer(second.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(200);
        verify(ip2LocationService, times(2)).getLocation();

        redis.expire(key, Duration.ofSeconds(1));
        await().atMost(Duration.ofSeconds(3))
                .untilAsserted(() -> assertThat(redis.hasKey(key)).isFalse());
    }

    private io.restassured.response.ValidatableResponse updateProfile(
            TokenPair pair,
            String nickname,
            String avatar,
            String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("nickname", nickname);
        body.put("avatarObjectKey", avatar);
        body.put("email", email);
        return given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(body)
                .post("/api/customer/profile/update")
                .then().statusCode(200);
    }

    private TokenPair login(String password) {
        Response response = given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", "8031234567",
                        "password", password))
                .post("/api/customer/login")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .extract().response();
        return new TokenPair(
                response.path("data.accessToken"),
                response.path("data.refreshToken"));
    }

    private Long customerId() {
        return jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '8031234567'",
                Long.class);
    }

    /** 查询当前测试 Customer 支付密码哈希。 */
    private String paymentPasswordHash() {
        return jdbc.queryForObject(
                "SELECT payment_password FROM nv_customer WHERE phone = '8031234567'",
                String.class);
    }

    private String passwordHash() {
        return jdbc.queryForObject(
                "SELECT password FROM nv_customer WHERE phone = '8031234567'",
                String.class);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    @Data
    private static final class TokenPair {
        private final String accessToken;
        private final String refreshToken;
    }
}
