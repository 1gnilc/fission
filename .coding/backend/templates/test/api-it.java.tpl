package {{basePackage}}.api;

import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class {{resourceName}}ApiIT {
    @LocalServerPort
    private int port;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        // 调用目标项目测试支持，恢复数据库、Redis 和必要基线数据。
    }

    @Test
    void create{{resourceName}}ReturnsTheStableApiContract() {
        given()
                .contentType("application/json")
                .body("""
                        {"code":"sample","name":"Sample"}
                        """)
        .when()
                .post("/{{resourcePath}}")
        .then()
                .statusCode(200)
                .body("code", equalTo("SUCCESS"));
    }
}
