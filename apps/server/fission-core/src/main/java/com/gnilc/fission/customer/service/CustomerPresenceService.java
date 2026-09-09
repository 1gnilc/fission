package com.gnilc.fission.customer.service;

import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.common.ip2.Ip2LocationResult;
import com.gnilc.fission.common.ip2.Ip2LocationService;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.dao.CustomerActivityHourDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 管理跨 Session 的 Customer Online Presence 和离线到在线网络快照。
 */
@Service
public class CustomerPresenceService {
    static final Duration ONLINE_TTL = Duration.ofMinutes(15);
    private static final String KEY_PREFIX = "customer:online:";
    private static final DefaultRedisScript<Long> TOUCH_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[1]) == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[2])
                return 0
            end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[2])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final Ip2LocationService ip2LocationService;
    private final CustomerDao customerDao;
    private final CustomerActivityHourDao activityHourDao;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    /** 创建 Customer Online Presence 服务。 */
    public CustomerPresenceService(
            StringRedisTemplate redis,
            Ip2LocationService ip2LocationService,
            CustomerDao customerDao,
            CustomerActivityHourDao activityHourDao,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.redis = redis;
        this.ip2LocationService = ip2LocationService;
        this.customerDao = customerDao;
        this.activityHourDao = activityHourDao;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    /** 创建或续期 Customer Online Presence。 */
    @Transactional
    public void touch(CustomerBo customer) {
        Long customerId = customer.getId();
        Instant activeTime = clock.instant();
        int lastActiveUpdated = customerDao.updateLastActiveTime(customerId, activeTime);
        if (lastActiveUpdated != 1) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.customer.presence.update.failed"));
        }
        Instant activeHour = activeTime.truncatedTo(ChronoUnit.HOURS);
        activityHourDao.insertIgnore(customerId, activeHour);
        String key = key(customerId);
        Long transition = redis.execute(
                TOUCH_SCRIPT,
                List.of(key),
                customerId.toString(),
                Long.toString(ONLINE_TTL.toSeconds()));
        if (!Long.valueOf(1L).equals(transition)) {
            return;
        }

        try {
            Ip2LocationResult network = ip2LocationService.getLocation();
            int updated = customerDao.updateActiveNetwork(
                    customerId,
                    network.getIp(),
                    network.getCountryCode(),
                    network.getRegion(),
                    network.getCity());
            if (updated != 1) {
                throw new UnknownErrorException(
                        i18nMessageService.get("system.customer.presence.update.failed"));
            }
        } catch (RuntimeException exception) {
            redis.delete(key);
            throw exception;
        }
    }

    /** 判断指定 Customer 当前是否在线。 */
    public boolean isOnline(Long customerId) {
        return customerId != null && redis.hasKey(key(customerId));
    }

    /** 批量统计给定 Customer IDs 中当前在线的数量。 */
    public long countOnline(List<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return 0L;
        }
        long count = 0L;
        int batchSize = 1000;
        for (int from = 0; from < customerIds.size(); from += batchSize) {
            int to = Math.min(customerIds.size(), from + batchSize);
            List<String> keys = customerIds.subList(from, to).stream()
                    .map(CustomerPresenceService::key)
                    .toList();
            Long batchCount = redis.countExistingKeys(keys);
            count += batchCount == null ? 0L : batchCount;
        }
        return count;
    }

    /** 生成 Customer Online Presence Redis Key。 */
    static String key(Long customerId) {
        return KEY_PREFIX + customerId;
    }
}
