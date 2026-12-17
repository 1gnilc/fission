package com.gnilc.fission.customer.support;

import com.gnilc.auth.authz.rbac.provider.cache.PermissionCacheService;
import com.gnilc.fission.common.ip2.Ip2LocationResult;
import com.gnilc.fission.common.ip2.Ip2LocationService;
import com.gnilc.test.cleanup.BaselineDataSeeder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import javax.sql.DataSource;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestConfiguration(proxyBeanMethods = false)
public class CustomerApiTestConfiguration {
    private static final String[] BASELINE_SCRIPTS = {
            "02_admin.sql",
            "03_framework_permissions.sql",
            "04_rbac_permissions.sql",
            "05_admin_permissions.sql",
            "06_i18n.sql",
            "07_rbac_admin.sql",
            "08_customer.sql",
            "09_customer_permissions.sql",
            "10_image.sql",
            "11_customer_finance.sql",
            "12_customer_operations.sql",
            "13_customer_deposit.sql",
            "14_customer_referral.sql",
            "15_customer_withdrawal.sql",
            "16_payment_banks.sql",
            "17_customer_finance_permissions.sql",
            "18_content.sql",
            "19_market.sql",
            "20_admin_operations.sql",
            "20_cash_bonus.sql", "20_compute_wallet.sql", "20_lottery.sql",
            "21_admin_capability_roles.sql"
    };

    @Bean
    BaselineDataSeeder customerApiBaselineDataSeeder(
            DataSource dataSource,
            PermissionCacheService cacheService) {
        return () -> {
            for (String script : BASELINE_SCRIPTS) {
                new ResourceDatabasePopulator(new ClassPathResource("sql/schema/" + script))
                        .execute(dataSource);
            }
            seedInviter(new JdbcTemplate(dataSource), 900_001L);
            cacheService.resetAll();
        };
    }

    @Bean
    @Primary
    Ip2LocationService customerApiIp2LocationService() {
        Ip2LocationService service = mock(Ip2LocationService.class);
        when(service.getLocation()).thenReturn(
                new Ip2LocationResult("203.0.113.7", "NG", "Lagos", "Lagos"));
        when(service.getRequestIp()).thenReturn("203.0.113.7");
        return service;
    }

    public static void seedInviter(JdbcTemplate jdbc, long id) {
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
                    ?, 'Inviter', NULL, 1, '123456', NULL,
                    '127.0.0.1', 'unknown', 'unknown', 'unknown'
                )
                """, id, id, password);
        jdbc.update("""
                INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
                SELECT 0, UTC_TIMESTAMP(6), NULL, ?, id
                  FROM az_role
                 WHERE code = 'customer' AND del = 0
                """, id);
    }
}
