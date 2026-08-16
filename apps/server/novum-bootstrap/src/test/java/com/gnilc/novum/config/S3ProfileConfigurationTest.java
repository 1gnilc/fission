package com.gnilc.novum.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class S3ProfileConfigurationTest {
    private static final Set<String> SECRET_BACKED_PROPERTIES = Set.of(
            "app.s3.endpoint",
            "app.s3.bucket",
            "app.s3.access-key",
            "app.s3.secret-key",
            "app.s3.public-base-url");
    private static final Set<String> DIRECT_PROPERTIES = Set.of(
            "app.s3.region",
            "app.s3.presign-expiry",
            "app.s3.pending-retention",
            "app.s3.cleanup-cron",
            "app.s3.cleanup-zone",
            "app.s3.max-file-size");

    private final YamlPropertySourceLoader loader = new YamlPropertySourceLoader();

    @Test
    void s3ConfigurationUsesSecretBackedProductionValues() throws IOException {
        PropertySource<?> base = load("application.yml");
        PropertySource<?> prod = load("application-prod.yml");

        SECRET_BACKED_PROPERTIES.forEach(property -> {
            assertThat(base.getProperty(property)).isNull();
            assertThat(String.valueOf(prod.getProperty(property)))
                    .as("%s must come from the deployment environment", property)
                    .matches("\\$\\{S3_[A-Z_]+}");
        });
        DIRECT_PROPERTIES.forEach(property -> {
            assertThat(base.getProperty(property)).isNull();
            assertThat(prod.getProperty(property)).isNotNull();
            assertThat(String.valueOf(prod.getProperty(property)).contains("${"))
                    .as("%s must be a direct value", property)
                    .isFalse();
        });
    }

    private PropertySource<?> load(String resourceName) throws IOException {
        var sources = loader.load(resourceName, new ClassPathResource(resourceName));
        assertThat(sources).hasSize(1);
        return sources.get(0);
    }
}
