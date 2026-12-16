package com.gnilc.fission;

import com.gnilc.fission.support.BootstrapContainerContextInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.jdbc.Sql;

import java.util.concurrent.CountDownLatch;

/** Keeps the complete application alive while Playwright exercises it. */
@SpringBootTest(
        classes = FissionBootApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@ContextConfiguration(initializers = BootstrapContainerContextInitializer.class)
@EnabledIfEnvironmentVariable(named = "RUN_E2E_SERVER", matches = "true")
class E2eServerIT {
    @Test
    @Sql(statements = """
            INSERT INTO sys_image (del, create_time, object_key, content_type, content_length, status)
            VALUES (0, UTC_TIMESTAMP(6), 'images/e2e-product.png', 'image/png', 128, 'READY');
            """)
    void serveUntilThePlaywrightProcessStops() throws InterruptedException {
        new CountDownLatch(1).await();
    }
}
