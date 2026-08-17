package com.gnilc.novum;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Novum Server 启动入口。 */
@SpringBootApplication(scanBasePackages = "com.gnilc.novum.inspector")
@MapperScan({
        "com.gnilc.novum.admin.dao",
        "com.gnilc.novum.content.dao",
        "com.gnilc.novum.customer.dao",
        "com.gnilc.novum.finance.dao",
        "com.gnilc.novum.image.dao",
        "com.gnilc.novum.i18n.dao",
        "com.gnilc.novum.setting.dao",
        "com.gnilc.novum.deposit.dao",
        "com.gnilc.novum.market.dao",
        "com.gnilc.novum.payment.dao",
        "com.gnilc.novum.referral.dao",
        "com.gnilc.novum.withdrawal.dao"
})
public class NovumBootApplication {
    /** 启动 Novum Server。 */
    public static void main(String[] args) {
        SpringApplication.run(NovumBootApplication.class, args);
    }
}
