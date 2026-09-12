package com.gnilc.fission.customer.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.common.ip2.Ip2LocationResult;
import com.gnilc.fission.common.ip2.Ip2LocationService;
import com.gnilc.fission.customer.dao.CustomerActivityHourDao;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Collection;
import java.util.stream.LongStream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.assertThat;

/** Customer Online Presence 与小时活跃事实行为测试。 */
class CustomerPresenceServiceTest {
    private static final Instant NOW = Instant.parse("2026-08-28T03:47:19.123456Z");
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final Ip2LocationService ip2LocationService = mock(Ip2LocationService.class);
    private final CustomerDao customerDao = mock(CustomerDao.class);
    private final CustomerActivityHourDao activityHours = mock(CustomerActivityHourDao.class);
    private final CustomerPresenceService presence = new CustomerPresenceService(
            redis,
            ip2LocationService,
            customerDao,
            activityHours,
            Clock.fixed(NOW, ZoneOffset.UTC),
            mock(I18nMessageService.class));

    @Test
    void touchRecordsTheUtcHourEvenWhenTheCustomerWasAlreadyOnline() {
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        when(redis.execute(
                any(DefaultRedisScript.class), anyList(), any(), any()))
                .thenReturn(0L);

        presence.touch(customer);

        verify(activityHours).insertIgnore(41L, Instant.parse("2026-08-28T03:00:00Z"));
        verify(ip2LocationService, never()).getLocation();
        verify(customerDao, never()).updateActiveNetwork(
                any(), any(), any(), any(), any(), any());
    }

    @Test
    void offlineToOnlineTransitionRecordsNetworkAndActiveTimeTogether() {
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        when(redis.execute(
                any(DefaultRedisScript.class), anyList(), any(), any()))
                .thenReturn(1L);
        when(ip2LocationService.getLocation()).thenReturn(
                new Ip2LocationResult("203.0.113.7", "NG", "Lagos", "Ikeja"));
        when(customerDao.updateActiveNetwork(
                41L, "203.0.113.7", "NG", "Lagos", "Ikeja", NOW))
                .thenReturn(1);

        presence.touch(customer);

        verify(customerDao).updateActiveNetwork(
                41L, "203.0.113.7", "NG", "Lagos", "Ikeja", NOW);
    }

    @Test
    void countOnlineChecksEligibleCustomerKeysInBoundedBatches() {
        List<Long> customerIds = LongStream.rangeClosed(1, 1001).boxed().toList();
        when(redis.countExistingKeys(any())).thenReturn(900L, 1L);

        long result = presence.countOnline(customerIds);

        assertThat(result).isEqualTo(901L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> keys = ArgumentCaptor.forClass(Collection.class);
        verify(redis, org.mockito.Mockito.times(2)).countExistingKeys(keys.capture());
        assertThat(keys.getAllValues()).extracting(Collection::size)
                .containsExactly(1000, 1);
        assertThat(keys.getAllValues().get(0)).contains(
                "customer:online:1", "customer:online:1000");
        assertThat(keys.getAllValues().get(1)).containsExactly("customer:online:1001");
    }
}
