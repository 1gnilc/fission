package com.gnilc.novum.content.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.novum.admin.support.AdminApiTestConfiguration;
import com.gnilc.novum.admin.support.AdminApiTestSupport;
import com.gnilc.novum.support.SystemContainerContextInitializer;
import com.gnilc.novum.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class ContentApiIT extends AdminApiTestSupport {
    private static final String COVER_KEY = "images/2026/08/14/cover.png";
    private static final String BODY_KEY = "images/2026/08/14/body.png";

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void bannerLifecycleKeepsManagedImagesAndProducesStablePublicOrder() {
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"images/missing.png\"}")
                .post("/api/banner/create")
                .then().statusCode(200).body("code", equalTo(10001));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_banner", Integer.class)).isZero();

        seedReadyImage(COVER_KEY);

        createBanner(admin, COVER_KEY);
        createBanner(admin, COVER_KEY);

        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/banner/page");
        page.then().statusCode(200)
                .body("data.totalCount", equalTo(2))
                .body("data.list[0].sort", equalTo(99))
                .body("data.list[0].enabled", equalTo(false));
        String firstId = page.path("data.list[0].id");
        String secondId = page.path("data.list[1].id");

        updateBanner(admin, firstId, COVER_KEY, 2);
        updateBanner(admin, secondId, COVER_KEY, 2);
        setBannerEnabled(admin, secondId, true);
        setBannerEnabled(admin, firstId, true);

        given().contentType(ContentType.JSON)
                .post("/api/banner/enabled/list")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data", hasSize(2))
                .body("data[0].id", equalTo(firstId))
                .body("data[1].id", equalTo(secondId))
                .body("data[0].imageObjectKey", nullValue())
                .body("data[0].imageUrl", equalTo("https://images.example.test/" + COVER_KEY));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/banner/remove/" + firstId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_image WHERE object_key = ? AND del = 0",
                Integer.class,
                COVER_KEY)).isEqualTo(1);
    }

    @Test
    void newsPreservesSafeHtmlSelectsLocaleAndCountsEveryPublicDetailRead() {
        seedReadyImage(COVER_KEY);
        seedReadyImage(BODY_KEY);
        TokenPair admin = loginAsDefaultAdmin();
        String body = "<p><strong>Exact body</strong></p><img data-object-key=\""
                + BODY_KEY + "\">";

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody(body))
                .post("/api/news/create")
                .then().statusCode(200).body("code", equalTo(0));

        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20,\"title\":\"Labarai\"}")
                .post("/api/news/page");
        page.then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].enabled", equalTo(false))
                .body("data.list[0].viewCount", equalTo("0"))
                .body("data.list[0].variants[0].title", equalTo(" English title "))
                .body("data.list[0].variants[0].body", equalTo(
                        "<p><strong>Exact body</strong></p><img data-object-key=\""
                                + BODY_KEY + "\" src=\"https://images.example.test/"
                                + BODY_KEY + "\">"));
        String newsId = page.path("data.list[0].id");
        assertThat(jdbc.queryForObject(
                "SELECT body FROM nv_news_variant WHERE news_id = ? AND locale = 'en-US'",
                String.class,
                Long.valueOf(newsId))).isEqualTo(body);
        assertThat(jdbc.queryForObject(
                "SELECT title FROM nv_news_variant WHERE news_id = ? AND locale = 'en-US'",
                String.class,
                Long.valueOf(newsId))).isEqualTo(" English title ");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/news/enable/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Accept-Language", "ha-NG")
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":10}")
                .post("/api/news/enabled/page")
                .then().statusCode(200)
                .body("data.list[0].title", equalTo("Labarai"))
                .body("data.list[0].coverImageObjectKey", nullValue())
                .body("data.list[0].publicationTime", equalTo("2026-08-01T10:15:30Z"));

        given().header("Accept-Language", "zh-CN")
                .post("/api/news/enabled/detail/" + newsId)
                .then().statusCode(200)
                .body("data.title", equalTo(" English title "))
                .body("data.author", equalTo("Quality Integration"))
                .body("data.coverImageObjectKey", nullValue())
                .body("data.body", equalTo("<p><strong>Exact body</strong></p><img data-object-key=\""
                        + BODY_KEY + "\" src=\"https://images.example.test/" + BODY_KEY + "\">"))
                .body("data.viewCount", equalTo("1"));
        given().header("Accept-Language", "en-US")
                .post("/api/news/enabled/detail/" + newsId)
                .then().statusCode(200)
                .body("data.viewCount", equalTo("2"));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"viewCount\":25}")
                .post("/api/news/view-count/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/news/disable/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));
        given().post("/api/news/enabled/detail/" + newsId)
                .then().statusCode(200)
                .body("code", equalTo(10002));
    }

    @Test
    void unsafeNewsHtmlIsRejectedWithoutCreatingNews() {
        seedReadyImage(COVER_KEY);
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody("<p>Safe text</p><script>alert(1)</script>"))
                .post("/api/news/create")
                .then().statusCode(200).body("code", equalTo(10001));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_news", Integer.class)).isZero();
    }

    @Test
    void announcementUsesLocaleFallbackAndRejectsASecondEnabledRecord() {
        TokenPair admin = loginAsDefaultAdmin();
        createAnnouncement(admin, "First announcement", "Sanarwa ta farko");
        createAnnouncement(admin, "Second announcement", "Sanarwa ta biyu");

        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/announcement/page");
        page.then().statusCode(200).body("data.totalCount", equalTo(2));
        String firstId = page.path("data.list[0].id");
        String secondId = page.path("data.list[1].id");

        assertThat(jdbc.queryForObject(
                "SELECT update_time IS NULL FROM nv_announcement WHERE id = ?",
                Boolean.class,
                Long.valueOf(firstId))).isTrue();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody("Updated announcement", "Sabunta sanarwa"))
                .post("/api/announcement/update/" + firstId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT update_time IS NOT NULL FROM nv_announcement WHERE id = ?",
                Boolean.class,
                Long.valueOf(firstId))).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT body FROM nv_announcement_variant"
                        + " WHERE announcement_id = ? AND locale = 'en-US'",
                String.class,
                Long.valueOf(firstId))).isEqualTo("<p> Exact announcement body </p>");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "variants": [
                            {"locale":"en-US","title":"Replacement","body":"<p>Body</p>"},
                            {"locale":"ha-NG","title":"   ","body":"<p>Body</p>"}
                          ]
                        }
                        """)
                .post("/api/announcement/update/" + firstId)
                .then().statusCode(200).body("code", equalTo(10001));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + firstId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + secondId)
                .then().statusCode(200).body("code", equalTo(10002));

        given().header("Accept-Language", "ha-NG")
                .post("/api/announcement/enabled/current")
                .then().statusCode(200)
                .body("data.title", equalTo("Sabunta sanarwa"));
        given().header("Accept-Language", "yo-NG")
                .post("/api/announcement/enabled/current")
                .then().statusCode(200)
                .body("data.title", equalTo("Updated announcement"));
    }

    @Test
    void concurrentBannerEnablesCannotExceedTen() throws Exception {
        seedReadyImage(COVER_KEY);
        TokenPair admin = loginAsDefaultAdmin();
        for (int index = 0; index < 11; index++) {
            createBanner(admin, COVER_KEY);
        }
        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/banner/page");
        List<String> ids = page.path("data.list.id");

        List<Integer> codes = enableConcurrently(admin, ids, "/api/banner/enable/");

        assertThat(codes).containsOnly(0, 10002);
        assertThat(codes.stream().filter(code -> code == 0)).hasSize(10);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_banner WHERE enabled = 1 AND del = 0",
                Integer.class)).isEqualTo(10);
    }

    @Test
    void concurrentAnnouncementEnablesCannotCreateTwoCurrentRecords() throws Exception {
        TokenPair admin = loginAsDefaultAdmin();
        createAnnouncement(admin, "First", "Na farko");
        createAnnouncement(admin, "Second", "Na biyu");
        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/announcement/page");
        List<String> ids = page.path("data.list.id");

        List<Integer> codes = enableConcurrently(
                admin,
                ids,
                "/api/announcement/enable/");

        assertThat(codes).containsExactlyInAnyOrder(0, 10002);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_announcement WHERE enabled = 1 AND del = 0",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void concurrentNewsDetailReadsReturnUniqueIncrementedViewCounts() throws Exception {
        seedReadyImage(COVER_KEY);
        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody("<p>Body</p>"))
                .post("/api/news/create")
                .then().statusCode(200).body("code", equalTo(0));
        String newsId = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/news/page")
                .then().statusCode(200)
                .extract().path("data.list[0].id");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/news/enable/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));

        int requestCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(requestCount);
        CyclicBarrier barrier = new CyclicBarrier(requestCount);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int index = 0; index < requestCount; index++) {
                futures.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return given()
                            .post("/api/news/enabled/detail/" + newsId)
                            .then()
                            .statusCode(200)
                            .body("code", equalTo(0))
                            .extract()
                            .path("data.viewCount");
                }));
            }

            List<String> viewCounts = new ArrayList<>();
            for (Future<String> future : futures) {
                viewCounts.add(future.get(20, TimeUnit.SECONDS));
            }
            assertThat(viewCounts).containsExactlyInAnyOrder(
                    "1", "2", "3", "4", "5", "6", "7", "8");
            assertThat(jdbc.queryForObject(
                    "SELECT view_count FROM nv_news WHERE id = ?",
                    Long.class,
                    Long.valueOf(newsId))).isEqualTo(8L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void ordinaryAdminCannotMutateEditorialContent() {
        seedReadyImage(COVER_KEY);
        TokenPair limited = loginAsLimitedAdmin();

        given().header("Authorization", bearer(limited.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"" + COVER_KEY + "\"}")
                .post("/api/banner/create")
                .then().statusCode(403);
        given().header("Authorization", bearer(limited.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody("<p>Body</p>"))
                .post("/api/news/create")
                .then().statusCode(403);
    }

    private void seedReadyImage(String objectKey) {
        jdbc.update("""
                INSERT INTO sys_image (
                    del, create_time, update_time, object_key,
                    content_type, content_length, status, expires_at
                ) VALUES (0, UTC_TIMESTAMP(6), NULL, ?, 'image/png', 128, 'READY', NULL)
                """, objectKey);
    }

    private List<Integer> enableConcurrently(
            TokenPair admin,
            List<String> ids,
            String routePrefix) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(ids.size());
        CyclicBarrier barrier = new CyclicBarrier(ids.size());
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (String id : ids) {
                futures.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return given()
                            .header("Authorization", bearer(admin.getAccessToken()))
                            .post(routePrefix + id)
                            .then()
                            .statusCode(200)
                            .extract()
                            .path("code");
                }));
            }
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> future : futures) {
                codes.add(future.get(20, TimeUnit.SECONDS));
            }
            return codes;
        } finally {
            executor.shutdownNow();
        }
    }

    private void createBanner(TokenPair admin, String objectKey) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"" + objectKey + "\",\"sort\":99}")
                .post("/api/banner/create")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private void updateBanner(TokenPair admin, String id, String objectKey, int sort) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"" + objectKey + "\",\"sort\":" + sort + "}")
                .post("/api/banner/update/" + id)
                .then().statusCode(200).body("code", equalTo(0));
    }

    private void setBannerEnabled(TokenPair admin, String id, boolean enabled) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/banner/" + (enabled ? "enable/" : "disable/") + id)
                .then().statusCode(200).body("code", equalTo(0));
    }

    private void createAnnouncement(TokenPair admin, String englishTitle, String hausaTitle) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody(englishTitle, hausaTitle))
                .post("/api/announcement/create")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private String announcementBody(String englishTitle, String hausaTitle) {
        return """
                {
                  "variants": [
                    {"locale":"en-US","title":"%s","body":"<p> Exact announcement body </p>"},
                    {"locale":"ha-NG","title":"%s","body":"<p> Exact Hausa body </p>"}
                  ]
                }
                """.formatted(englishTitle, hausaTitle);
    }

    private String newsBody(String body) {
        return """
                {
                  "coverImageObjectKey": "%s",
                  "publicationTime": "2026-08-01T10:15:30Z",
                  "variants": [
                    {"locale":"en-US","title":" English title ","body":"%s"},
                    {"locale":"ha-NG","title":"Labarai","body":"<p>Jikin labari</p>"}
                  ]
                }
                """.formatted(COVER_KEY, body.replace("\"", "\\\""));
    }
}
