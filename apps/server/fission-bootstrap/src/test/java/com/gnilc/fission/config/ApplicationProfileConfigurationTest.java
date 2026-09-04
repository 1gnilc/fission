package com.gnilc.fission.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.PropertySourcesPropertyResolver;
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
    private static final Map<String, String> TEST_DATABASE_ENVIRONMENT = Map.of(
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
    void testDatabaseAndS3ConfigurationUsesSafeEnvironmentBackedDefaults()
            throws IOException {
        PropertySource<?> test = load("application-test.yml");

        TEST_DATABASE_ENVIRONMENT.forEach((property, environment) ->
                assertEnvironmentBacked(test, property, environment));
        SECRET_BACKED_PROPERTIES.forEach(property ->
                assertTestS3EnvironmentBacked(test, property));
        DIRECT_PROPERTIES.forEach(property ->
                assertTestS3EnvironmentBacked(test, property));

        assertThat(String.valueOf(test.getProperty("spring.datasource.password")))
                .contains("dev-placeholder");
        assertThat(String.valueOf(test.getProperty("spring.datasource.url")))
                .contains("/fission?")
                .contains("useAffectedRows=true")
                .contains("useUnicode=true")
                .contains("connectionTimeZone=%2B00:00")
                .contains("forceConnectionTimeZoneToSession=true")
                .contains("preserveInstants=true")
                .contains("characterEncoding=utf-8");
        assertThat(String.valueOf(test.getProperty("app.s3.access-key")))
                .contains("dev-placeholder");
        assertThat(String.valueOf(test.getProperty("app.s3.secret-key")))
                .contains("dev-placeholder");
    }

    @Test
    void loggingUsesEnvironmentBackedRollingFileLimits() throws IOException {
        PropertySource<?> base = load("application.yml");

        assertThat(base.getProperty("spring.application.name")).isEqualTo("fission");
        assertThat(base.getProperty("logging.file.name"))
                .isEqualTo("${LOG_FILE:logs/${spring.application.name:fission}.log}");
        assertThat(base.getProperty("logging.logback.rollingpolicy.max-file-size"))
                .isEqualTo("${LOG_MAX_FILE_SIZE:20MB}");
        assertThat(base.getProperty("logging.logback.rollingpolicy.max-history"))
                .isEqualTo("${LOG_MAX_HISTORY:30}");
        assertThat(base.getProperty("logging.logback.rollingpolicy.total-size-cap"))
                .isEqualTo("${LOG_TOTAL_SIZE_CAP:5GB}");
        assertThat(base.getProperty("logging.logback.rollingpolicy.clean-history-on-start"))
                .isEqualTo("${LOG_CLEAN_HISTORY_ON_START:true}");

        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(base);
        PropertySourcesPropertyResolver resolver = new PropertySourcesPropertyResolver(sources);
        assertThat(resolver.getProperty("logging.file.name")).isEqualTo("logs/fission.log");
    }

    private void assertTestS3EnvironmentBacked(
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
