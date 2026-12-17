package com.gnilc.fission.support;

import com.gnilc.test.container.SharedTestContainers;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

public final class SystemModuleContextInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        SharedTestContainers.initializeMySqlSchema(
                "sql/schema/01_rbac.sql",
                "sql/schema/02_admin.sql",
                "sql/schema/03_framework_permissions.sql",
                "sql/schema/04_rbac_permissions.sql",
                "sql/schema/05_admin_permissions.sql",
                "sql/schema/06_i18n.sql",
                "sql/schema/07_rbac_admin.sql",
                "sql/schema/08_customer.sql",
                "sql/schema/09_customer_permissions.sql",
                "sql/schema/10_image.sql",
                "sql/schema/11_customer_finance.sql",
                "sql/schema/12_customer_operations.sql",
                "sql/schema/13_customer_deposit.sql",
                "sql/schema/14_customer_referral.sql",
                "sql/schema/15_customer_withdrawal.sql",
                "sql/schema/16_payment_banks.sql",
                "sql/schema/17_customer_finance_permissions.sql",
                "sql/schema/18_content.sql",
                "sql/schema/19_market.sql",
                "sql/schema/20_admin_operations.sql",
                "sql/schema/20_cash_bonus.sql", "sql/schema/20_compute_wallet.sql", "sql/schema/20_lottery.sql",
                "sql/schema/21_admin_capability_roles.sql");
        TestPropertyValues.of(
                "server.servlet.context-path=/api",
                "spring.messages.basename=i18n/common/messages,i18n/rbac/messages,i18n/system/messages",
                "spring.messages.fallback-to-system-locale=false",
                "app.i18n.default-locale=en-US",
                "app.s3.endpoint=http://127.0.0.1:9",
                "app.s3.region=auto",
                "app.s3.bucket=test-images",
                "app.s3.access-key=test-access-key",
                "app.s3.secret-key=test-secret-key",
                "app.s3.public-base-url=https://images.example.test",
                "app.s3.cleanup-cron=-",
                "mybatis-plus.configuration.map-underscore-to-camel-case=true",
                "mybatis-plus.global-config.db-config.logic-delete-field=del",
                "mybatis-plus.global-config.db-config.logic-delete-value=1",
                "mybatis-plus.global-config.db-config.logic-not-delete-value=0",
                "mybatis-plus.global-config.db-config.id-type=auto"
        ).applyTo(context);
    }
}
