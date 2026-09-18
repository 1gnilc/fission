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

    /**
     * 记录客户的 UTC 小时活动事实并续期十五分钟在线状态；只有离线转在线时更新网络快照。
     * 在线状态存于 Redis，不参与数据库事务；首次网络快照写入失败时删除本次在线标记并继续抛出异常。
     */
    @Transactional
    public void touch(CustomerBo customer) {
        Long customerId = customer.getId();
        Instant activeHour = clock.instant().truncatedTo(ChronoUnit.HOURS);
        // 每次活动都补小时事实，唯一键消除重复；持续在线的客户也会跨入新的统计小时。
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

    /** 仅判断指定客户的在线 TTL 是否存在；是否启用或参与统计由调用方另行限定。 */
    public boolean isOnline(Long customerId) {
        return customerId != null && redis.hasKey(key(customerId));
    }

    /** 批量统计调用方提供的客户集合中仍在线的数量；调用方负责客户分类、状态筛选及 ID 去重。 */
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
