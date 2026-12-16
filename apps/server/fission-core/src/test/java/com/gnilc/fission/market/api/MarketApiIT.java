package com.gnilc.fission.market.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import lombok.Value;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static io.restassured.RestAssured.given;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class MarketApiIT extends AdminApiTestSupport {
    private static final String ALL_WORK_WEEKDAYS =
            "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY";
    private static final LocalDate PREVIOUS_WORK_DATE = LocalDate.of(2000, 1, 1);

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void allowCompleteWorkOnEveryWeekday() {
        grantDefaultAdminRoles(
                jdbc,
                "market:category:manage",
                "market:product:manage");
        assertThat(jdbc.update("""
                UPDATE nv_setting
                   SET value = ?
                 WHERE name = 'WORK_SCHEDULE_WEEKDAYS'
                """, ALL_WORK_WEEKDAYS)).isEqualTo(1);
    }

    @Test
    void adminLifecycleUsesPhysicalDeletionAndBackendOwnedMutationRules() {
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        createCategory(admin, "Solar", "SOLAR");
        Long categoryId = categoryId("SOLAR");

        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(Map.of("name", "solar", "code", "SOLAR_2"))
                .post("/api/market/category/create")
                .then().statusCode(200)
                .body("error", equalTo("Product category name or code already exists."));

        String image = readyImage("images/market-solar.png");
        createProduct(admin, categoryId, "Solar One", image, 1, "100.00", "1.00");
        Long productId = productId("Solar One");

        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(Map.of("id", categoryId, "name", "Solar Renamed", "code", "CHANGED"))
                .post("/api/market/category/update")
                .then().statusCode(200)
                .body("error", equalTo("This product category is in use, so its code cannot be changed."));
        given().header("Authorization", admin)
                .post("/api/market/category/remove/{id}", categoryId)
                .then().statusCode(200)
                .body("error", equalTo("This product category is in use and cannot be deleted."));

        given().header("Authorization", admin)
                .post("/api/market/product/remove/{id}", productId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_product WHERE id = ?", Integer.class, productId)).isZero();
        given().header("Authorization", admin)
                .post("/api/market/category/remove/{id}", categoryId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_product_category WHERE id = ?", Integer.class, categoryId)).isZero();
    }

    @Test
    void vipUsesCumulativeExperienceAndPromotesImmediatelyWithoutDowngrading() {
        grantDefaultAdminRoles(jdbc, "setting:customer-operations:manage", "customer:account:manage");
        MarketFixture fixture = prepareMarket("VIP", "VIP", "Membership", "100.25", "1.00");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        given().header("Authorization", fixture.getCustomerBearer())
                .post("/api/setting/vip-level").then().statusCode(403);
        given().header("Authorization", admin).post("/api/setting/vip-level").then()
                .statusCode(200).body("data.rules.size()", equalTo(0));
        purchase(fixture).then().body("data.vipLevel", equalTo(0))
                .body("data.vipExperience", equalTo("100.25"));
        updateVipRules(admin, "100.25").then().body("code", equalTo(0));
        vipProgress(fixture).then().body("data.vipLevel", equalTo(1))
                .body("data.remainingExperience", equalTo("100.25"));
        updateVipRules(admin, "0.001").then().body("code", org.hamcrest.Matchers.not(0));
        vipProgress(fixture).then().body("data.rules[0].experienceThreshold", equalTo("100.25"));

        jdbc.update("UPDATE nv_product SET max_active_orders = 3 WHERE id = ?", fixture.getProductId());
        updateVipRules(admin, "30.00").then().body("code", equalTo(0));
        vipProgress(fixture).then().body("data.vipLevel", equalTo(3));
        purchase(fixture).then().body("data.previousVipLevel", equalTo(3))
                .body("data.vipLevel", equalTo(6))
                .body("data.earnedExperience", equalTo("100.25"))
                .body("data.vipExperience", equalTo("200.50"));
        updateVipRules(admin, "100.00").then().body("code", equalTo(0));
        vipProgress(fixture).then().body("data.vipLevel", equalTo(6))
                .body("data.nextVipLevel", equalTo(7))
                .body("data.remainingExperience", equalTo("499.50"));
        given().header("Authorization", admin).contentType(ContentType.JSON)
                .body(Map.of("vipLevel", 6, "currentPage", 1, "pageSize", 10))
                .post("/api/customer/page").then()
                .body("data.list.size()", equalTo(1))
                .body("data.list[0].vipExperience", equalTo("200.50"));
        given().header("Authorization", admin).get("/api/customer/info/{id}", fixture.getCustomerId())
                .then().body("data.vipLevel", equalTo(6))
                .body("data.remainingExperience", equalTo("499.50"));
        updateVipRules(admin, "10.00").then().body("code", equalTo(0));
        purchase(fixture).then().body("data.previousVipLevel", equalTo(10))
                .body("data.vipLevel", equalTo(10))
                .body("data.vipExperience", equalTo("300.75"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_setting_log", Integer.class)).isZero();
    }

    private Response updateVipRules(String admin, String step) {
        return updateVipRules(admin, step, level -> "0.00");
    }

    private Response updateVipRules(String admin, String step, java.util.function.IntFunction<String> bonus) {
        var rules = java.util.stream.IntStream.rangeClosed(1, 10)
                .mapToObj(level -> Map.of("vipLevel", level, "experienceThreshold",
                        new BigDecimal(step).multiply(BigDecimal.valueOf(level)).toPlainString(),
                        "vipBonusRate", bonus.apply(level)))
                .toList();
        return given().header("Authorization", admin).contentType(ContentType.JSON)
                .body(Map.of("rules", rules)).post("/api/setting/vip-level/update");
    }

    @Test
    void workUsesCurrentVipLevelOncePerBatchAndPreservesPostedBonuses() {
        grantDefaultAdminRoles(jdbc, "setting:customer-operations:manage");
        MarketFixture fixture = prepareMarket("Bonus", "BONUS", "Bonus Product", "10000.00", "2.00");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        jdbc.update("UPDATE nv_customer SET balance = 50000 WHERE id = ?", fixture.getCustomerId());
        jdbc.update("UPDATE nv_product SET max_active_orders = 3 WHERE id = ?", fixture.getProductId());
        updateVipRules(admin, "10000", level -> level == 1 ? "0.25" : "0.50").then()
                .statusCode(200).body("code", equalTo(0));
        for (String invalid : List.of("-0.01", "0.001", "100.01", "0.10", "")) {
            updateVipRules(admin, "5000", level -> level == 2 ? invalid : "0.25").then()
                    .statusCode(200).body("code", not(0));
        }
        vipProgress(fixture).then().body("data.rules[1].vipBonusRate", equalTo("0.50"))
                .body("data.rules[0].experienceThreshold", equalTo("10000.00"));

        String first = purchase(fixture).then().body("data.vipLevel", equalTo(1)).extract().path("data.id");
        purchase(fixture).then().body("data.vipLevel", equalTo(2));
        work(fixture).then().statusCode(200).body("data.totalEarnings", equalTo("500.00"))
                .body("data.completedOrderCount", equalTo(2));
        transfer(fixture, first, "250.00", "123456").then().body("code", equalTo(0));

        updateVipRules(admin, "50000", level -> "0.10").then().body("code", equalTo(0));
        vipProgress(fixture).then().body("data.vipLevel", equalTo(2))
                .body("data.vipExperience", equalTo("20000.00"));
        jdbc.update("UPDATE nv_customer SET daily_earning_rate_override = 3.00 WHERE id = ?",
                fixture.getCustomerId());
        purchase(fixture).then().body("code", equalTo(0));
        work(fixture).then().body("data.totalEarnings", equalTo("310.00"))
                .body("data.completedOrderCount", equalTo(1));
        given().header("Authorization", fixture.getCustomerBearer())
                .post("/api/market/product/summary").then()
                .body("data[0].earnedAmount", equalTo("810.00"))
                .body("data[0].earningBalance", equalTo("560.00"));
        given().header("Authorization", fixture.getCustomerBearer()).contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/market/ledger/page").then()
                .body("data.list.findAll { it.type == 'EARNING' }.vipBonusAmount",
                        equalTo(List.of("10.00", "50.00", "50.00")))
                .body("data.list.findAll { it.type != 'EARNING' }.vipBonusAmount",
                        equalTo(List.of("0.00", "0.00", "0.00", "0.00")));
    }

    private Response vipProgress(MarketFixture fixture) {
        return given().header("Authorization", fixture.getCustomerBearer())
                .post("/api/vip-level/progress");
    }

    @Test
    void concurrentPurchasesRespectTheLimitAndWorkOnlyCreditsPendingOrders() {
        MarketFixture fixture = prepareMarket("Batch", "BATCH", "Batch One");
        jdbc.update("UPDATE nv_product SET max_active_orders = 3 WHERE id = ?", fixture.getProductId());
        purchase(fixture).then().body("code", equalTo(0));
        work(fixture).then().body("data.completedOrderCount", equalTo(1));
        List<Response> purchases = concurrently(3, () -> purchase(fixture));
        assertThat(purchases.stream().filter(this::succeeded)).hasSize(2);
        vipProgress(fixture).then().body("data.vipExperience", equalTo("300.00"));
        given().header("Authorization", fixture.getCustomerBearer())
                .post("/api/market/product/summary").then()
                .body("data[0].activeOrderCount", equalTo(3))
                .body("data[0].workCompletedToday", equalTo(false));

        jdbc.update("UPDATE nv_product SET max_active_orders = 1, status = 'DISABLED' WHERE id = ?",
                fixture.getProductId());
        List<Response> work = concurrently(2, () -> work(fixture));
        assertThat(work.stream().filter(this::succeeded)).singleElement().satisfies(response ->
                response.then().body("data.completedOrderCount", equalTo(2))
                        .body("data.totalEarnings", equalTo("2.00")));
        assertThat(jdbc.queryForList("""
                SELECT completed_days FROM nv_customer_product_order WHERE product_id = ?
                """, Integer.class, fixture.getProductId())).containsExactly(1, 1, 1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(DISTINCT order_no) FROM nv_customer_product_ledger
                WHERE product_id = ? AND type = 1
                """, Integer.class, fixture.getProductId())).isEqualTo(3);
        jdbc.update("UPDATE nv_product SET status = 'ENABLED' WHERE id = ?", fixture.getProductId());
        purchase(fixture).then().body("error", equalTo("You have reached the purchase limit for this product."));
    }

    @Test
    void failureOnTheSecondOrderRollsBackTheEntireWorkBatch() {
        grantDefaultAdminRoles(jdbc, "setting:customer-operations:manage");
        MarketFixture fixture = prepareMarket("Work rollback", "WORK_ROLLBACK", "Batch rollback");
        updateVipRules(bearer(loginAsDefaultAdmin().getAccessToken()), "100", level -> "0.50")
                .then().body("code", equalTo(0));
        jdbc.update("UPDATE nv_product SET max_active_orders = 2 WHERE id = ?", fixture.getProductId());
        purchase(fixture).then().body("code", equalTo(0));
        String second = purchase(fixture).then().body("code", equalTo(0)).extract().path("data.id");
        jdbc.execute("""
                CREATE TRIGGER reject_second_work_earning BEFORE INSERT ON nv_customer_product_ledger
                FOR EACH ROW BEGIN
                    IF NEW.order_id = %d THEN
                        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'test second earning failure';
                    END IF;
                END
                """.formatted(Long.parseLong(second)));
        try {
            work(fixture).then().statusCode(500).body("code", equalTo(10000));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS reject_second_work_earning");
        }
        assertThat(jdbc.queryForList("SELECT completed_days FROM nv_customer_product_order", Integer.class))
                .containsExactly(0, 0);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_customer_product_ledger WHERE type = 1",
                Integer.class)).isZero();
        work(fixture).then().body("data.totalEarnings", equalTo("3.00"));
    }

    private Response work(MarketFixture fixture) {
        return given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON).body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work");
    }

    @Test
    void customerPurchaseWorkAndTransferRemainAtomicAndTraceable() {
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        createCategory(admin, "Compute", "COMPUTE");
        Long categoryId = categoryId("COMPUTE");
        String image = readyImage("images/market-compute.png");
        createProduct(admin, categoryId, "Compute One", image, 1, "100.00", "1.00");
        Long productId = productId("Compute One");
        Long customerId = customerId();
        jdbc.update("UPDATE nv_customer SET balance = 1000.00, payment_password = ? WHERE id = ?",
                new BCryptPasswordEncoder().encode("123456"), customerId);
        String customer = bearer(loginCustomer());

        Response purchase = given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of("productId", productId, "paymentPassword", "123456"))
                .post("/api/market/order/purchase")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("IN_PROGRESS"))
                .body("data.amount", equalTo("100.00"))
                .body("data.product.categoryCode", equalTo("COMPUTE"))
                .body("data.product.imageUrl", equalTo("https://images.example.test/" + image))
                .extract().response();
        String orderId = purchase.path("data.id");
        purchase.then().body("data.product", not(hasKey("dailyEarningRate")));
        given().post("/api/market/product/list").then().body("data[0]", not(hasKey("dailyEarningRate")));
        given().header("Authorization", admin).contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20)).post("/api/market/product/page").then()
                .body("data.list[0].dailyEarningRate", equalTo("1.00"))
                .body("data.list[0].imageUrl", equalTo("https://images.example.test/" + image));

        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?", BigDecimal.class, customerId))
                .isEqualByComparingTo("900.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_ledger WHERE type = 2", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE type = 'PRODUCT_PURCHASE'", Integer.class))
                .isEqualTo(1);

        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of("productId", productId, "paymentPassword", "123456"))
                .post("/api/market/order/purchase")
                .then().statusCode(200)
                .body("error", equalTo("You have reached the purchase limit for this product."));

        String currentImage = readyImage("images/market-compute-current.png");
        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(productBody(productId, categoryId, "Compute Current", currentImage, 1,
                        "100.00", "1.00", "DISABLED"))
                .post("/api/market/product/update")
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(Map.of("id", categoryId, "name", "Compute Current Category", "code", "COMPUTE"))
                .post("/api/market/category/update")
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of("productId", productId))
                .post("/api/market/product/complete-work")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.completedOrderCount", equalTo(1))
                .body("data.totalEarnings", equalTo("1.00"));
        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of("productId", productId))
                .post("/api/market/product/complete-work")
                .then().statusCode(200)
                .body("error", equalTo("Today's work task has already been completed."));

        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "orderId", orderId,
                        "amount", "0.40",
                        "paymentPassword", "123456"))
                .post("/api/market/order/transfer-out")
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "orderId", orderId,
                        "amount", "0.40",
                        "paymentPassword", "123456"))
                .post("/api/market/order/transfer-out")
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "orderId", orderId,
                        "amount", "0.40",
                        "paymentPassword", "123456"))
                .post("/api/market/order/transfer-out")
                .then().statusCode(200)
                .body("error", equalTo("Earning balance is insufficient."));
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?", BigDecimal.class, customerId))
                .isEqualByComparingTo("900.80");
        assertThat(jdbc.queryForObject(
                "SELECT earning_balance FROM nv_customer_product_order WHERE id = ?",
                BigDecimal.class, Long.valueOf(orderId))).isEqualByComparingTo("0.20");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE type = 'PRODUCT_EARNING_TRANSFER'",
                Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM nv_customer_ledger customer_ledger
                JOIN nv_customer_product_ledger product_ledger
                  ON CAST(customer_ledger.ref AS UNSIGNED) = product_ledger.id
                WHERE customer_ledger.type = 'PRODUCT_PURCHASE'
                  AND customer_ledger.direction = 'EXPENSE'
                  AND product_ledger.type = 2
                  AND customer_ledger.amount = product_ledger.amount
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM nv_customer_ledger customer_ledger
                JOIN nv_customer_product_ledger product_ledger
                  ON CAST(customer_ledger.ref AS UNSIGNED) = product_ledger.id
                WHERE customer_ledger.type = 'PRODUCT_EARNING_TRANSFER'
                  AND customer_ledger.direction = 'INCOME'
                  AND product_ledger.type = 3
                  AND customer_ledger.amount = product_ledger.amount
                """, Integer.class)).isEqualTo(2);

        given().header("Authorization", customer)
                .post("/api/market/product/summary")
                .then().statusCode(200)
                .body("data[0].earningBalance", equalTo("0.20"))
                .body("data[0].earnedAmount", equalTo("1.00"))
                .body("data[0].workCompletedToday", equalTo(true))
                .body("data[0].withdrawableOrders[0].orderId", equalTo(orderId));

        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(productBody(productId, categoryId, "Compute Current", currentImage, 1,
                        "120.00", "1.00", "DISABLED"))
                .post("/api/market/product/update")
                .then().statusCode(200)
                .body("error", equalTo(
                        "This product is in use, so its period, amount, and daily base earning rate cannot be changed."));

        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/market/order/page")
                .then().statusCode(200)
                .body("data.list[0].product", not(hasKey("dailyEarningRate")))
                .body("data.list[0].product.name", equalTo("Compute Current"))
                .body("data.list[0].product.categoryName", equalTo("Compute Current Category"))
                .body("data.list[0].product.categoryCode", equalTo("COMPUTE"))
                .body("data.list[0].product.imageUrl", equalTo("https://images.example.test/" + currentImage))
                .body("data.list[0].product.status", equalTo("DISABLED"));
        given().header("Authorization", customer)
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/market/ledger/page")
                .then().statusCode(200)
                .body("data.list.type", hasItems("TRANSFER_IN", "EARNING", "TRANSFER_OUT"))
                .body("data.list[0].product", not(hasKey("dailyEarningRate")))
                .body("data.list[0].product.name", equalTo("Compute Current"))
                .body("data.list[0].product.categoryName", equalTo("Compute Current Category"))
                .body("data.list[0].product.imageUrl", equalTo("https://images.example.test/" + currentImage))
                .body("data.list[0].product.status", equalTo("DISABLED"));
        given().header("Authorization", admin)
                .post("/api/market/product/remove/{id}", productId)
                .then().statusCode(200)
                .body("error", equalTo("This product is in use and cannot be deleted."));
    }

    @Test
    void marketAuthorizationSeparatesPublicCustomerAndAdminOperations() {
        given().post("/api/market/product/list")
                .then().statusCode(200).body("code", equalTo(0));
        given().contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/market/order/page")
                .then().statusCode(403);

        String customer = bearer(loginCustomer());
        given().header("Authorization", customer)
                .post("/api/market/category/list")
                .then().statusCode(403);
    }

    @Test
    void productValidationRejectsUnreadyImagesAndOutOfRangeEconomics() {
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        createCategory(admin, "Validation", "VALIDATION");
        Long categoryId = categoryId("VALIDATION");

        assertProductCreateFails(admin,
                productBody(null, categoryId, "Bad Image", "images/missing.png", 1,
                        "100.00", "1.00", "ENABLED"),
                "Product image must reference a ready Managed Image.");

        String image = readyImage("images/market-validation.png");
        Map<String, Object> invalidPeriod = productBody(
                null, categoryId, "Bad Period", image, 1, "100.00", "1.00", "ENABLED");
        invalidPeriod.put("periodDays", 0);
        assertProductCreateFails(admin, invalidPeriod,
                "Product period must be between 1 and 3650 days.");
        assertProductCreateFails(admin,
                productBody(null, categoryId, "Bad Amount", image, 1,
                        "0.00", "1.00", "ENABLED"),
                "Product amount must be between 0.01 and 9999999999.99 NGN with at most two decimal places.");
        assertProductCreateFails(admin,
                productBody(null, categoryId, "Bad Rate", image, 1,
                        "100.00", "100.01", "ENABLED"),
                "Daily base earning rate must be between 0.01 and 100.00 with at most two decimal places.");
        Map<String, Object> badLimit = productBody(null, categoryId, "Bad Limit", image, 0,
                "100.00", "1.00", "ENABLED");
        badLimit.put("maxActiveOrders", 0);
        assertProductCreateFails(admin, badLimit, "Purchase limit must be a positive integer.");
        badLimit.put("maxActiveOrders", 1.5);
        given().header("Authorization", admin).contentType(ContentType.JSON)
                .body(badLimit).post("/api/market/product/create")
                .then().body("code", org.hamcrest.Matchers.not(0));
        assertProductCreateFails(admin,
                productBody(null, categoryId, "Bad Priority", image, -1,
                        "100.00", "1.00", "ENABLED"),
                "Sort priority must be a non-negative integer.");
    }

    @Test
    void productIdentityUniquenessImmutabilityAndRequiredStatusAreEnforced() {
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        createCategory(admin, "Identity", "IDENTITY");
        createCategory(admin, "Identity Other", "IDENTITY_OTHER");
        Long categoryId = categoryId("IDENTITY");
        Long otherCategoryId = categoryId("IDENTITY_OTHER");
        String image = readyImage("images/market-identity.png");
        createProduct(admin, categoryId, "Identity One", image, 1, "100.00", "1.00");
        Long productId = productId("Identity One");

        assertProductCreateFails(admin,
                productBody(null, otherCategoryId, "identity one", image, 2,
                        "100.00", "1.00", "ENABLED"),
                "Product name already exists.");

        Map<String, Object> missingStatus = productBody(
                null, otherCategoryId, "Missing Status", image, 2,
                "100.00", "1.00", "ENABLED");
        missingStatus.remove("status");
        assertProductCreateFails(admin, missingStatus, "Product status is required.");

        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(productBody(productId, otherCategoryId, "Identity One", image, 1,
                        "100.00", "1.00", "ENABLED"))
                .post("/api/market/product/update")
                .then().statusCode(200)
                .body("error", equalTo("Product category cannot be changed after creation."));
        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(productBody(productId, categoryId, "Identity One", image, 2,
                        "100.00", "1.00", "ENABLED"))
                .post("/api/market/product/update")
                .then().statusCode(200)
                .body("code", equalTo(0));
        createProduct(admin, categoryId, "Identity Two", image, 2, "100.00", "1.00");
        createProduct(admin, otherCategoryId, "First", image, 5, "100.00", "1.00");
        given().post("/api/market/product/list").then().statusCode(200)
                .body("data.name", equalTo(List.of("First", "Identity One", "Identity Two")))
                .body("data[0].maxActiveOrders", equalTo(1));
    }

    @Test
    void disabledProductBlocksPurchaseAndOrderEndsAtConfiguredLocalBoundary() {
        MarketFixture disabled = prepareMarket("Disabled", "DISABLED", "Disabled One");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        Long categoryId = categoryId("DISABLED");
        String image = jdbc.queryForObject(
                "SELECT image FROM nv_product WHERE id = ?", String.class, disabled.getProductId());
        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(productBody(disabled.getProductId(), categoryId, "Disabled One", image, 1,
                        "100.00", "1.00", "DISABLED"))
                .post("/api/market/product/update")
                .then().statusCode(200).body("code", equalTo(0));

        purchase(disabled).then().statusCode(200)
                .body("error", equalTo("This product is disabled and cannot be purchased."));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order", Integer.class)).isZero();

        MarketFixture timing = prepareMarket("Timing", "TIMING", "Timing One");
        Response response = purchase(timing).then().statusCode(200)
                .body("code", equalTo(0)).extract().response();
        Instant startTime = Instant.parse(response.path("data.startTime"));
        Instant endTime = Instant.parse(response.path("data.endTime"));
        ZoneId workTimeZone = ZoneId.of("Africa/Lagos");
        assertThat(endTime.atZone(workTimeZone).toLocalTime()).isEqualTo(LocalTime.MIDNIGHT);
        assertThat(endTime.atZone(workTimeZone).toLocalDate())
                .isEqualTo(startTime.atZone(workTimeZone).toLocalDate().plusDays(30));
    }

    @Test
    void productLedgerFailureRollsBackTheCompletePurchaseTransaction() {
        MarketFixture fixture = prepareMarket("Rollback", "ROLLBACK", "Rollback One");
        int orderCount = count("nv_customer_product_order");
        int productLedgerCount = count("nv_customer_product_ledger");
        int customerLedgerCount = count("nv_customer_ledger");
        BigDecimal balance = jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?", BigDecimal.class,
                fixture.getCustomerId());
        jdbc.execute("""
                CREATE TRIGGER nv_market_test_product_ledger_insert_reject
                BEFORE INSERT ON nv_customer_product_ledger
                FOR EACH ROW
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'test product ledger failure'
                """);
        try {
            purchase(fixture).then().statusCode(500).body("code", equalTo(10000));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS nv_market_test_product_ledger_insert_reject");
        }

        assertThat(count("nv_customer_product_order")).isEqualTo(orderCount);
        assertThat(count("nv_customer_product_ledger")).isEqualTo(productLedgerCount);
        assertThat(count("nv_customer_ledger")).isEqualTo(customerLedgerCount);
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?", BigDecimal.class,
                fixture.getCustomerId())).isEqualByComparingTo(balance);
    }

    @Test
    void insufficientPurchaseRollsBackAndExpiredProductCanBePurchasedAgain() {
        MarketFixture fixture = prepareMarket(
                "Boundary", "BOUNDARY", "Boundary One", "0.01", "0.01");
        jdbc.update("UPDATE nv_customer SET balance = 0.00 WHERE id = ?", fixture.getCustomerId());

        purchase(fixture).then().statusCode(200)
                .body("error", equalTo("Available balance is insufficient."));
        assertThat(jdbc.queryForObject(
                "SELECT vip_experience FROM nv_customer WHERE id = ?", BigDecimal.class, fixture.getCustomerId()))
                .isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order", Integer.class)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_ledger", Integer.class)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE type = 'PRODUCT_PURCHASE'", Integer.class))
                .isZero();

        jdbc.update("UPDATE nv_customer SET balance = 1.00 WHERE id = ?", fixture.getCustomerId());
        String firstOrderId = purchase(fixture).then().statusCode(200)
                .body("code", equalTo(0)).extract().path("data.id");
        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work")
                .then().statusCode(200)
                .body("data.totalEarnings", equalTo("0.01"));

        jdbc.update("UPDATE nv_customer_product_order SET end_time = UTC_TIMESTAMP(6) WHERE id = ?",
                Long.valueOf(firstOrderId));
        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work")
                .then().statusCode(200)
                .body("error", equalTo("Work is not available for this order today."));
        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "orderId", firstOrderId,
                        "amount", "0.01",
                        "paymentPassword", "123456"))
                .post("/api/market/order/transfer-out")
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT earning_balance FROM nv_customer_product_order WHERE id = ?",
                BigDecimal.class, Long.valueOf(firstOrderId))).isEqualByComparingTo("0.00");
        purchase(fixture).then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order WHERE product_id = ?",
                Integer.class, fixture.getProductId())).isEqualTo(2);
    }

    @Test
    void customerOrderAndLedgerAccessRemainOwnerScopedAndDisabledCustomersAreBlocked() {
        MarketFixture fixture = prepareMarket("Ownership", "OWNERSHIP", "Ownership One");
        String orderId = purchase(fixture).path("data.id");
        Long otherCustomerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '80666888'", Long.class);
        jdbc.update("UPDATE nv_customer SET payment_password = ? WHERE id = ?",
                new BCryptPasswordEncoder().encode("123456"), otherCustomerId);
        String otherCustomer = bearer(loginDefaultCustomer());

        given().header("Authorization", otherCustomer)
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/market/order/page")
                .then().statusCode(200).body("data.list.size()", equalTo(0));
        given().header("Authorization", otherCustomer)
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/market/ledger/page")
                .then().statusCode(200).body("data.list.size()", equalTo(0));
        given().header("Authorization", otherCustomer)
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work")
                .then().statusCode(200).body("error", equalTo("Work is not available for this order today."));

        jdbc.update("UPDATE nv_customer SET status = 0 WHERE id = ?", fixture.getCustomerId());
        purchase(fixture).then().statusCode(401);
        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work")
                .then().statusCode(401);
        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "orderId", orderId,
                        "amount", "0.01",
                        "paymentPassword", "123456"))
                .post("/api/market/order/transfer-out")
                .then().statusCode(401);
    }

    @Test
    void concurrentPurchasesCreateOneSameProductOrderAndSerializeFirstUseWithAdministration() {
        MarketFixture fixture = prepareMarket("Purchase", "PURCHASE", "Purchase One");

        List<Response> responses = concurrently(2, () -> purchase(fixture));

        assertThat(responses.stream().filter(this::succeeded)).hasSize(1);
        assertThat(responses.stream().map(response -> response.path("error")).toList())
                .contains("You have reached the purchase limit for this product.");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order WHERE customer_id = ? AND product_id = ?",
                Integer.class, fixture.getCustomerId(), fixture.getProductId())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_ledger WHERE type = 2",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE type = 'PRODUCT_PURCHASE'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class, fixture.getCustomerId())).isEqualByComparingTo("900.00");

        MarketFixture raceFixture = prepareMarket("Race", "RACE", "Race One");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        Long categoryId = categoryId("RACE");
        String image = jdbc.queryForObject(
                "SELECT image FROM nv_product WHERE id = ?", String.class, raceFixture.getProductId());
        List<Response> raceResponses = concurrently(List.of(
                () -> purchase(raceFixture),
                () -> given().header("Authorization", admin)
                        .contentType(ContentType.JSON)
                        .body(productBody(raceFixture.getProductId(), categoryId, "Race One", image, 1,
                                "120.00", "1.00", "ENABLED"))
                        .post("/api/market/product/update")));

        Response purchaseResponse = raceResponses.get(0);
        Response updateResponse = raceResponses.get(1);
        assertThat(succeeded(purchaseResponse)).isTrue();
        assertThat(succeeded(updateResponse)
                || "This product is in use, so its period, amount, and daily base earning rate cannot be changed."
                .equals(updateResponse.path("error"))).isTrue();
        BigDecimal orderAmount = jdbc.queryForObject(
                "SELECT amount FROM nv_customer_product_order WHERE product_id = ?",
                BigDecimal.class, raceFixture.getProductId());
        BigDecimal productAmount = jdbc.queryForObject(
                "SELECT amount FROM nv_product WHERE id = ?", BigDecimal.class,
                raceFixture.getProductId());
        assertThat(orderAmount).isEqualByComparingTo(productAmount);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order WHERE customer_id = ? AND end_time > UTC_TIMESTAMP(6)",
                Integer.class, raceFixture.getCustomerId())).isEqualTo(2);
    }

    @Test
    void concurrentDifferentProductPurchasesOnOneCustomerFormOneBalanceChain() {
        MarketFixture first = prepareMarket(
                "Parallel A", "PARALLEL_A", "Parallel Product A");
        MarketFixture second = prepareMarket(
                "Parallel B", "PARALLEL_B", "Parallel Product B");

        List<Response> responses = concurrently(List.of(
                () -> purchase(first),
                () -> purchase(second)));

        assertThat(responses).allSatisfy(response -> assertThat(succeeded(response)).isTrue());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order WHERE customer_id = ?",
                Integer.class,
                first.getCustomerId())).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                first.getCustomerId())).isEqualByComparingTo("800.000000");
        List<Map<String, Object>> movements = jdbc.queryForList("""
                SELECT balance_before, balance_after
                  FROM nv_customer_ledger
                 WHERE customer_id = ?
                   AND type = 'PRODUCT_PURCHASE'
                 ORDER BY id
                """, first.getCustomerId());
        assertThat(movements).hasSize(2);
        assertThat((BigDecimal) movements.get(0).get("balance_before"))
                .isEqualByComparingTo("1000.000000");
        assertThat((BigDecimal) movements.get(0).get("balance_after"))
                .isEqualByComparingTo("900.000000");
        assertThat((BigDecimal) movements.get(1).get("balance_before"))
                .isEqualByComparingTo("900.000000");
        assertThat((BigDecimal) movements.get(1).get("balance_after"))
                .isEqualByComparingTo("800.000000");
    }

    @Test
    void categoryRemovalAndProductCreationCannotLeaveAnOrphanProduct() {
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        createCategory(admin, "Category Race", "CATEGORY_RACE");
        Long categoryId = categoryId("CATEGORY_RACE");
        String image = readyImage("images/category-race.png");

        List<Response> responses = concurrently(List.of(
                () -> given().header("Authorization", admin)
                        .contentType(ContentType.JSON)
                        .body(productBody(
                                null,
                                categoryId,
                                "Category Race Product",
                                image,
                                1,
                                "100.00",
                                "1.00",
                                "ENABLED"))
                        .post("/api/market/product/create"),
                () -> given().header("Authorization", admin)
                        .post("/api/market/category/remove/{id}", categoryId)));

        assertThat(responses.stream().filter(this::succeeded)).hasSize(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_product product
                  LEFT JOIN nv_product_category category
                    ON category.id = product.category_id
                 WHERE category.id IS NULL
                """, Integer.class)).isZero();
    }

    @Test
    void productRemovalAndPurchaseCannotLeaveOrphanFinancialRecords() {
        MarketFixture fixture = prepareMarket(
                "Product Race", "PRODUCT_RACE", "Product Race Item");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());

        List<Response> responses = concurrently(List.of(
                () -> purchase(fixture),
                () -> given().header("Authorization", admin)
                        .post("/api/market/product/remove/{id}", fixture.getProductId())));

        assertThat(responses.stream().filter(this::succeeded)).hasSize(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_customer_product_order product_order
                  LEFT JOIN nv_product product
                    ON product.id = product_order.product_id
                 WHERE product.id IS NULL
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_customer_product_ledger product_ledger
                  LEFT JOIN nv_customer_product_order product_order
                    ON product_order.id = product_ledger.order_id
                  LEFT JOIN nv_product product
                    ON product.id = product_ledger.product_id
                 WHERE product_order.id IS NULL OR product.id IS NULL
                """, Integer.class)).isZero();
        int orderCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order WHERE customer_id = ?",
                Integer.class,
                fixture.getCustomerId());
        int movementCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_customer_ledger
                 WHERE customer_id = ? AND type = 'PRODUCT_PURCHASE'
                """, Integer.class, fixture.getCustomerId());
        assertThat(movementCount).isEqualTo(orderCount);
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                fixture.getCustomerId())).isEqualByComparingTo(
                orderCount == 1 ? "900.000000" : "1000.000000");
    }

    @Test
    void concurrentDailyWorkCreatesOneEarning() {
        MarketFixture fixture = prepareMarket("Work", "WORK", "Work One");
        String orderId = purchase(fixture).path("data.id");
        jdbc.update("""
                UPDATE nv_customer_product_order
                SET completed_days = 1,
                    earned_amount = 1.00,
                    earning_balance = 1.00,
                    last_earning = 1.00,
                    last_earning_date = ?
                WHERE id = ?
                """, PREVIOUS_WORK_DATE, Long.valueOf(orderId));
        jdbc.update("""
                INSERT INTO nv_customer_product_ledger (
                    del, create_time, order_id, order_no, customer_id,
                    product_id, type, amount, work_date
                )
                SELECT 0, UTC_TIMESTAMP(6), id, order_no, customer_id,
                       product_id, 1, 1.00, ?
                FROM nv_customer_product_order WHERE id = ?
                """, PREVIOUS_WORK_DATE, Long.valueOf(orderId));
        ZoneId workTimeZone = workScheduleTimeZone();
        LocalDate workDateBeforeRequests = LocalDate.now(workTimeZone);

        List<Response> responses = concurrently(2, () -> given()
                .header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work"));
        LocalDate workDateAfterRequests = LocalDate.now(workTimeZone);

        assertThat(responses.stream().filter(this::succeeded)).hasSize(1);
        assertThat(responses.stream().map(response -> response.path("error")).toList())
                .contains("Today's work task has already been completed.");
        assertThat(jdbc.queryForObject(
                "SELECT completed_days FROM nv_customer_product_order WHERE id = ?",
                Integer.class, Long.valueOf(orderId))).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT earned_amount FROM nv_customer_product_order WHERE id = ?",
                BigDecimal.class, Long.valueOf(orderId))).isEqualByComparingTo("2.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_ledger WHERE order_id = ? AND type = 1",
                Integer.class, Long.valueOf(orderId))).isEqualTo(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(DISTINCT work_date) FROM nv_customer_product_ledger
                WHERE order_id = ? AND type = 1
                """, Integer.class, Long.valueOf(orderId))).isEqualTo(2);
        LocalDate storedWorkDate = jdbc.queryForObject("""
                SELECT last_earning_date FROM nv_customer_product_order WHERE id = ?
                """, LocalDate.class, Long.valueOf(orderId));
        assertThat(storedWorkDate).isIn(workDateBeforeRequests, workDateAfterRequests);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_customer_product_ledger
                WHERE order_id = ? AND type = 1 AND work_date = ?
                """, Integer.class, Long.valueOf(orderId), storedWorkDate)).isEqualTo(1);
    }

    @Test
    void paymentPasswordFailuresBlockFinancialOperationsWithoutSideEffects() {
        MarketFixture fixture = prepareMarket("Password", "PASSWORD", "Password One");

        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId(), "paymentPassword", "000000"))
                .post("/api/market/order/purchase")
                .then().statusCode(200)
                .body("error", equalTo("Current payment password is incorrect."));
        assertThat(jdbc.queryForObject(
                "SELECT vip_experience FROM nv_customer WHERE id = ?", BigDecimal.class, fixture.getCustomerId()))
                .isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order", Integer.class)).isZero();

        String orderId = purchase(fixture).then().statusCode(200)
                .body("code", equalTo(0)).extract().path("data.id");
        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work")
                .then().statusCode(200).body("code", equalTo(0));

        for (int attempt = 0; attempt < 4; attempt++) {
            transfer(fixture, orderId, "0.10", "000000")
                    .then().statusCode(200)
                    .body("error", equalTo("Current payment password is incorrect."));
        }
        transfer(fixture, orderId, "0.10", "000000")
                .then().statusCode(200)
                .body("error", equalTo("Payment password is locked. Try again in 30 minutes."));
        transfer(fixture, orderId, "0.10", "123456")
                .then().statusCode(200)
                .body("error", equalTo("Payment password is locked. Try again in 30 minutes."));

        assertThat(jdbc.queryForObject(
                "SELECT earning_balance FROM nv_customer_product_order WHERE id = ?",
                BigDecimal.class, Long.valueOf(orderId))).isEqualByComparingTo("1.00");
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class, fixture.getCustomerId())).isEqualByComparingTo("900.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_ledger WHERE order_id = ? AND type = 3",
                Integer.class, Long.valueOf(orderId))).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE type = 'PRODUCT_EARNING_TRANSFER'",
                Integer.class)).isZero();
    }

    @Test
    void concurrentTransfersCannotOverdrawEarningBalance() {
        MarketFixture fixture = prepareMarket("Transfer", "TRANSFER", "Transfer One");
        String orderId = purchase(fixture).path("data.id");
        given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of("productId", fixture.getProductId()))
                .post("/api/market/product/complete-work")
                .then().statusCode(200).body("code", equalTo(0));

        List<Response> responses = concurrently(2, () -> given()
                .header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "orderId", orderId,
                        "amount", "0.75",
                        "paymentPassword", "123456"))
                .post("/api/market/order/transfer-out"));

        assertThat(responses.stream().filter(this::succeeded)).hasSize(1);
        assertThat(responses.stream().map(response -> response.path("error")).toList())
                .contains("Earning balance is insufficient.");
        assertThat(jdbc.queryForObject(
                "SELECT earning_balance FROM nv_customer_product_order WHERE id = ?",
                BigDecimal.class, Long.valueOf(orderId))).isEqualByComparingTo("0.25");
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class, fixture.getCustomerId())).isEqualByComparingTo("900.75");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_ledger WHERE order_id = ? AND type = 3",
                Integer.class, Long.valueOf(orderId))).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE type = 'PRODUCT_EARNING_TRANSFER'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void concurrentDifferentOrderTransfersOnOneCustomerFormOneBalanceChain() {
        MarketFixture first = prepareMarket(
                "Transfer A", "TRANSFER_A", "Transfer Product A");
        MarketFixture second = prepareMarket(
                "Transfer B", "TRANSFER_B", "Transfer Product B");
        String firstOrderId = purchase(first).path("data.id");
        String secondOrderId = purchase(second).path("data.id");
        for (MarketFixture fixture : List.of(first, second)) {
            given().header("Authorization", first.getCustomerBearer())
                    .contentType(ContentType.JSON)
                    .body(Map.of("productId", fixture.getProductId()))
                    .post("/api/market/product/complete-work")
                    .then().statusCode(200).body("code", equalTo(0));
        }

        List<Response> responses = concurrently(List.of(
                () -> transfer(first, firstOrderId, "0.75", "123456"),
                () -> transfer(second, secondOrderId, "0.75", "123456")));

        assertThat(responses).allSatisfy(response -> assertThat(succeeded(response)).isTrue());
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                first.getCustomerId())).isEqualByComparingTo("801.500000");
        List<Map<String, Object>> movements = jdbc.queryForList("""
                SELECT balance_before, balance_after
                  FROM nv_customer_ledger
                 WHERE customer_id = ?
                   AND type = 'PRODUCT_EARNING_TRANSFER'
                 ORDER BY id
                """, first.getCustomerId());
        assertThat(movements).hasSize(2);
        assertThat((BigDecimal) movements.get(0).get("balance_before"))
                .isEqualByComparingTo("800.000000");
        assertThat((BigDecimal) movements.get(0).get("balance_after"))
                .isEqualByComparingTo("800.750000");
        assertThat((BigDecimal) movements.get(1).get("balance_before"))
                .isEqualByComparingTo("800.750000");
        assertThat((BigDecimal) movements.get(1).get("balance_after"))
                .isEqualByComparingTo("801.500000");
    }

    private MarketFixture prepareMarket(String categoryName, String code, String productName) {
        return prepareMarket(categoryName, code, productName, "100.00", "1.00");
    }

    private MarketFixture prepareMarket(
            String categoryName,
            String code,
            String productName,
            String amount,
            String rate) {
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        createCategory(admin, categoryName, code);
        Long categoryId = categoryId(code);
        String image = readyImage("images/market-" + code.toLowerCase() + ".png");
        createProduct(admin, categoryId, productName, image, 1, amount, rate);
        Long customerId = customerId();
        jdbc.update("UPDATE nv_customer SET balance = 1000.00, payment_password = ? WHERE id = ?",
                new BCryptPasswordEncoder().encode("123456"), customerId);
        return new MarketFixture(
                customerId, productId(productName), bearer(loginCustomer()));
    }

    private Response purchase(MarketFixture fixture) {
        return given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "productId", fixture.getProductId(),
                        "paymentPassword", "123456"))
                .post("/api/market/order/purchase");
    }

    private Response transfer(
            MarketFixture fixture,
            String orderId,
            String amount,
            String paymentPassword) {
        return given().header("Authorization", fixture.getCustomerBearer())
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "orderId", orderId,
                        "amount", amount,
                        "paymentPassword", paymentPassword))
                .post("/api/market/order/transfer-out");
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private void assertProductCreateFails(
            String admin,
            Map<String, Object> body,
            String expectedError) {
        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(body)
                .post("/api/market/product/create")
                .then().statusCode(200).body("error", equalTo(expectedError));
    }

    private boolean succeeded(Response response) {
        return Integer.valueOf(0).equals(response.path("code"));
    }

    private List<Response> concurrently(int count, Callable<Response> request) {
        return concurrently(java.util.stream.IntStream.range(0, count)
                .mapToObj(ignored -> request)
                .toList());
    }

    private List<Response> concurrently(List<Callable<Response>> requests) {
        int count = requests.size();
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(count);
        try {
            List<Future<Response>> futures = requests.stream()
                    .map(request -> executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Concurrent requests did not start together");
                        }
                        return request.call();
                    }))
                    .toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return futures.stream().map(this::awaitResponse).toList();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while coordinating concurrent requests", exception);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private Response awaitResponse(Future<Response> future) {
        try {
            return future.get(30, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for a concurrent response", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new AssertionError("Concurrent request failed", exception);
        }
    }

    private void createCategory(String admin, String name, String code) {
        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(Map.of("name", name, "code", code))
                .post("/api/market/category/create")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private void createProduct(
            String admin,
            Long categoryId,
            String name,
            String image,
            int priority,
            String amount,
            String rate) {
        given().header("Authorization", admin)
                .contentType(ContentType.JSON)
                .body(productBody(null, categoryId, name, image, priority, amount, rate, "ENABLED"))
                .post("/api/market/product/create")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private Map<String, Object> productBody(
            Long id,
            Long categoryId,
            String name,
            String image,
            int priority,
            String amount,
            String rate,
            String status) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        if (id != null) body.put("id", id);
        body.put("categoryId", categoryId);
        body.put("name", name);
        body.put("image", image);
        body.put("periodDays", 30);
        body.put("amount", amount);
        body.put("dailyEarningRate", rate);
        body.put("priority", priority);
        body.put("status", status);
        return body;
    }

    private String readyImage(String objectKey) {
        jdbc.update("""
                INSERT INTO sys_image (
                    del, create_time, object_key, content_type, content_length, status
                ) VALUES (0, UTC_TIMESTAMP(6), ?, 'image/png', 128, 'READY')
                """, objectKey);
        return objectKey;
    }

    private Long categoryId(String code) {
        return jdbc.queryForObject(
                "SELECT id FROM nv_product_category WHERE code = ?", Long.class, code);
    }

    private Long productId(String name) {
        return jdbc.queryForObject("SELECT id FROM nv_product WHERE name = ?", Long.class, name);
    }

    private Long customerId() {
        return jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '8031234567'", Long.class);
    }

    private ZoneId workScheduleTimeZone() {
        String timeZone = jdbc.queryForObject("""
                SELECT value
                  FROM nv_setting
                 WHERE name = 'WORK_SCHEDULE_TIME_ZONE'
                """, String.class);
        return ZoneId.of(timeZone);
    }

    private String loginCustomer() {
        return given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", "8031234567",
                        "password", "Strong#123"))
                .post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.accessToken");
    }

    private String loginDefaultCustomer() {
        return given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", "80666888",
                        "password", "aA80666888.."))
                .post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.accessToken");
    }

    @Value
    private static class MarketFixture {
        Long customerId;
        Long productId;
        String customerBearer;
    }
}
