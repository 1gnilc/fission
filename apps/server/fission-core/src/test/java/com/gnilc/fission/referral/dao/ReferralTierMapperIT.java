package com.gnilc.fission.referral.dao;

import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class ReferralTierMapperIT {
    @Autowired private ReferralTierDao referralTierDao;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void queriesKeepTheFixedManagedOrder() {
        jdbc.update("DELETE FROM nv_referral_tier");
        jdbc.update("""
                INSERT INTO nv_referral_tier
                    (create_time, tier, threshold, rate, sort_order)
                VALUES
                    (UTC_TIMESTAMP(6), 'DIAMOND', 20, 20.00, 3),
                    (UTC_TIMESTAMP(6), 'GOLD', 3, 13.00, 1),
                    (UTC_TIMESTAMP(6), 'PLATINUM', 10, 16.00, 2)
                """);

        assertThat(referralTierDao.selectManaged())
                .extracting(ReferralTierBo::getTier)
                .containsExactly("GOLD", "PLATINUM", "DIAMOND");
        assertThat(referralTierDao.selectManagedForUpdate())
                .extracting(ReferralTierBo::getSortOrder)
                .containsExactly(1, 2, 3);
    }
}
