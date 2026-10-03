package com.gnilc.fission.support;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.TaskScheduler;

import static org.mockito.Mockito.mock;

@SpringBootConfiguration
@EnableAutoConfiguration
@AutoConfigurationPackage(basePackages = "com.gnilc.fission")
public class SystemTestApplication {
    @Bean
    TaskScheduler taskScheduler() {
        // Cached test contexts share the database; only explicit test calls may advance scheduled work.
        return mock(TaskScheduler.class);
    }
}
