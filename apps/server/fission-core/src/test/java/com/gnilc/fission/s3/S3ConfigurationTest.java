package com.gnilc.fission.s3;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证必需 S3 配置缺失时 Spring 上下文启动失败，不连接真实对象存储。 */
class S3ConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(S3Configuration.class);

    @Test
    void incompleteS3ConfigurationPreventsApplicationStartup() {
        contextRunner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasRootCauseMessage("S3 endpoint must be configured.");
        });
    }
}
