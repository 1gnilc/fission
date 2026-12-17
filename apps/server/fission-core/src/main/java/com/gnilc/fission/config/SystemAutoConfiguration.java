package com.gnilc.fission.config;

import com.gnilc.fission.compute.ComputeWalletSettingKeys;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.gnilc.auth.authn.servlet.config.ServletAuthenticationAutoConfiguration;
import com.gnilc.auth.authz.config.AuthorizationAutoConfiguration;
import com.gnilc.auth.authz.rbac.config.ServletRbacAuthorizationAutoConfiguration;
import com.gnilc.auth.authz.servlet.config.ServletAuthorizationAutoConfiguration;
import com.gnilc.common.config.LongNumberJacksonConfiguration;
import com.gnilc.common.config.MyMetaObjectHandler;
import com.gnilc.common.config.MybatisPlusConfiguration;
import com.gnilc.common.config.ServletCorsConfiguration;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.common.ip2.Ip2LocationProperties;
import com.gnilc.fission.common.ip2.Ip2LocationService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.payment.config.PaymentProperties;
import com.gnilc.fission.payment.config.PaymentRedissonConfiguration;
import com.gnilc.fission.s3.S3Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** 装配 Fission Server 的系统领域组件。 */
@AutoConfiguration(before = {
        ServletAuthenticationAutoConfiguration.class,
        AuthorizationAutoConfiguration.class,
        ServletAuthorizationAutoConfiguration.class
}, after = {
        ServletRbacAuthorizationAutoConfiguration.class,
        MybatisPlusAutoConfiguration.class,
        RedisAutoConfiguration.class
})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({SqlSessionFactory.class, StringRedisTemplate.class})
@ComponentScan(basePackages = {
        "com.gnilc.fission.admin",
        "com.gnilc.fission.auth",
        "com.gnilc.fission.authz",
        "com.gnilc.fission.cashbonus",
        "com.gnilc.fission.content",
        "com.gnilc.fission.compute",
        "com.gnilc.fission.customer",
        "com.gnilc.fission.deposit",
        "com.gnilc.fission.finance",
        "com.gnilc.fission.image",
        "com.gnilc.fission.i18n",
        "com.gnilc.fission.lottery",
        "com.gnilc.fission.market",
        "com.gnilc.fission.payment",
        "com.gnilc.fission.referral",
        "com.gnilc.fission.session",
        "com.gnilc.fission.setting",
        "com.gnilc.fission.statistics",
        "com.gnilc.fission.withdrawal"
},
        excludeFilters = @ComponentScan.Filter(type = FilterType.ANNOTATION, classes = Configuration.class))
@EnableConfigurationProperties({Ip2LocationProperties.class, PaymentProperties.class})
@Import({
        ComputeWalletSettingKeys.class,
        Ip2LocationService.class,
        LongNumberJacksonConfiguration.class,
        MyMetaObjectHandler.class,
        MybatisPlusConfiguration.class,
        ServletCorsConfiguration.class,
        RestExceptionHandlingConfiguration.class,
        PaymentRedissonConfiguration.class,
        I18nMessageService.class,
        S3Configuration.class,
        UserContextService.class
})
public class SystemAutoConfiguration {

    /** 提供 Customer 凭证服务使用的 BCrypt 编码器。 */
    @Bean
    BCryptPasswordEncoder customerPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }

}
