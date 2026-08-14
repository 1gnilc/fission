package com.gnilc.novum;

import com.gnilc.novum.support.BootstrapContainerContextInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.util.concurrent.CountDownLatch;

/** Keeps the complete application alive while Playwright exercises it. */
@SpringBootTest(
        classes = NovumBootApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@ContextConfiguration(initializers = BootstrapContainerContextInitializer.class)
@EnabledIfEnvironmentVariable(named = "RUN_E2E_SERVER", matches = "true")
@Import(E2eServerIT.CustomerInvitationFixture.class)
class E2eServerIT {
    @Test
    void serveUntilThePlaywrightProcessStops() throws InterruptedException {
        new CountDownLatch(1).await();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class CustomerInvitationFixture {
        @Bean
        ApplicationRunner e2eCustomerInvitationFixture(JdbcTemplate jdbc) {
            return arguments -> {
                long id = 900_001L;
                String password = new BCryptPasswordEncoder().encode("Strong#123");
                jdbc.update("""
                        INSERT INTO az_user (id, del, create_time, update_time)
                        VALUES (?, 0, UTC_TIMESTAMP(6), NULL)
                        """, id);
                jdbc.update("""
                        INSERT INTO nv_customer (
                            id, del, create_time, update_time, user_id, dial_code, phone,
                            password, nickname, avatar, status, invitation_code, referrer_id,
                            reg_ip, reg_country_code, reg_region, reg_city
                        ) VALUES (
                            ?, 0, UTC_TIMESTAMP(6), NULL, ?, '234', '8031234567',
                            ?, 'E2E Inviter', NULL, 1, '123456', NULL,
                            '127.0.0.1', 'unknown', 'unknown', 'unknown'
                        )
                        """, id, id, password);
                jdbc.update("""
                        INSERT INTO az_user_role (
                            del, create_time, update_time, user_id, role_id
                        )
                        SELECT 0, UTC_TIMESTAMP(6), NULL, ?, id
                          FROM az_role
                         WHERE code = 'customer' AND del = 0
                        """, id);
            };
        }
    }
}
