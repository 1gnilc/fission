package com.gnilc.fission;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Fission Server 启动入口。 */
@SpringBootApplication(scanBasePackages = "com.gnilc.fission.inspector")
@MapperScan({
        "com.gnilc.fission.admin.dao",
        "com.gnilc.fission.cashbonus.dao",
        "com.gnilc.fission.content.dao",
        "com.gnilc.fission.customer.dao",
        "com.gnilc.fission.compute.dao",
        "com.gnilc.fission.finance.dao",
        "com.gnilc.fission.image.dao",
        "com.gnilc.fission.i18n.dao",
        "com.gnilc.fission.setting.dao",
        "com.gnilc.fission.deposit.dao",
        "com.gnilc.fission.market.dao",
        "com.gnilc.fission.lottery.dao",
        "com.gnilc.fission.payment.dao",
        "com.gnilc.fission.referral.dao",
        "com.gnilc.fission.statistics.dao",
        "com.gnilc.fission.withdrawal.dao"
})
public class FissionBootApplication {
    /** 启动 Fission Server。 */
    public static void main(String[] args) {
        SpringApplication.run(FissionBootApplication.class, args);
    }
}
