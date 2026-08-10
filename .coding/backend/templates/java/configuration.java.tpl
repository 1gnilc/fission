package {{basePackage}}.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({{resourceName}}Properties.class)
public class {{resourceName}}Configuration {
}
