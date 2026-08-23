package com.gnilc.fission.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationProfileConfigurationTest {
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
    private static final Map<String, String> DEVELOPMENT_DATABASE_ENVIRONMENT = Map.of(
            "spring.datasource.url", "SPRING_DATASOURCE_URL",
            "spring.datasource.username", "SPRING_DATASOURCE_USERNAME",
            "spring.datasource.password", "SPRING_DATASOURCE_PASSWORD");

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

    @Test
    void developmentDatabaseAndS3ConfigurationUsesSafeEnvironmentBackedDefaults()
            throws IOException {
        PropertySource<?> development = load("application-dev.yml");

        DEVELOPMENT_DATABASE_ENVIRONMENT.forEach((property, environment) ->
                assertEnvironmentBacked(development, property, environment));
        SECRET_BACKED_PROPERTIES.forEach(property ->
                assertDevelopmentS3EnvironmentBacked(development, property));
        DIRECT_PROPERTIES.forEach(property ->
                assertDevelopmentS3EnvironmentBacked(development, property));

        assertThat(String.valueOf(development.getProperty("spring.datasource.password")))
                .contains("dev-placeholder");
        assertThat(String.valueOf(development.getProperty("spring.datasource.url")))
                .contains("/fission?")
                .contains("useAffectedRows=true")
                .contains("useUnicode=true")
                .contains("connectionTimeZone=%2B00:00")
                .contains("forceConnectionTimeZoneToSession=true")
                .contains("preserveInstants=true")
                .contains("characterEncoding=utf-8");
        assertThat(String.valueOf(development.getProperty("app.s3.access-key")))
                .contains("dev-placeholder");
        assertThat(String.valueOf(development.getProperty("app.s3.secret-key")))
                .contains("dev-placeholder");
    }

    private void assertDevelopmentS3EnvironmentBacked(
            PropertySource<?> source,
            String property) {
        String environment = "APP_S3_" + property.substring("app.s3.".length())
                .replace('-', '_')
                .toUpperCase(Locale.ROOT);
        assertEnvironmentBacked(source, property, environment);
    }

    private void assertEnvironmentBacked(
            PropertySource<?> source,
            String property,
            String environment) {
        assertThat(String.valueOf(source.getProperty(property)))
                .as("%s must use %s with a development fallback", property, environment)
                .startsWith("${" + environment + ":")
                .endsWith("}");
    }

    private PropertySource<?> load(String resourceName) throws IOException {
        var sources = loader.load(resourceName, new ClassPathResource(resourceName));
        assertThat(sources).hasSize(1);
        return sources.get(0);
    }
}
