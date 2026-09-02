package com.gnilc.fission;

import com.gnilc.auth.authn.servlet.filter.ServletAuthenticationFilter;
import com.gnilc.auth.authz.decision.AccessDecision;
import com.gnilc.auth.authz.servlet.filter.ServletAuthorizationFilter;
import com.gnilc.fission.admin.service.AdminService;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.image.support.ObjectKeyToUrlProcessor;
import com.gnilc.fission.support.BootstrapContainerContextInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = FissionBootApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = BootstrapContainerContextInitializer.class)
@TestPropertySource(properties = {
        "app.s3.endpoint=http://127.0.0.1:9",
        "app.s3.region=auto",
        "app.s3.bucket=test-images",
        "app.s3.access-key=test-access-key",
        "app.s3.secret-key=test-secret-key",
        "app.s3.public-base-url=https://images.example.test",
        "app.s3.cleanup-cron=-"
})
class ApplicationContextIT {
    @Autowired
    private ApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void productionAutoConfigurationsComposeTheCompleteApplication() {
        assertThat(context.getBean(AdminService.class)).isNotNull();
        assertThat(context.getBean(ImageService.class)).isNotNull();
        assertThat(context.getBean(ObjectKeyToUrlProcessor.class)).isNotNull();
        assertThat(context.getBean(AccessDecision.class)).isNotNull();
        assertThat(context.getBean(ServletAuthenticationFilter.class)).isNotNull();
        assertThat(context.getBean(ServletAuthorizationFilter.class)).isNotNull();
        assertThat(context.getBean(StringRedisTemplate.class)).isNotNull();
    }

    @Test
    void deploymentSqlRegistersEveryApplicationEndpointPermission() {
        Set<String> endpointPermissions = new TreeSet<>();
        requestMappingHandlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            if (!handler.getBeanType().getPackageName().startsWith("com.gnilc.")) {
                return;
            }

            Set<RequestMethod> methods = mapping.getMethodsCondition().getMethods();
            assertThat(methods)
                    .as("HTTP methods for %s", handler)
                    .isNotEmpty();
            for (String pattern : mapping.getPatternValues()) {
                for (RequestMethod method : methods) {
                    endpointPermissions.add(method.name() + ":" + pattern);
                }
            }
        });

        Set<String> deployedPermissions = new TreeSet<>(jdbc.queryForList("""
                SELECT code
                  FROM az_permission
                 WHERE del = 0
                   AND code <> '*:/error'
                """, String.class));

        assertThat(deployedPermissions).containsExactlyElementsOf(endpointPermissions);
    }
}
