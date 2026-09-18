package com.gnilc.fission.customer.cache;

import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordResetDto;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.cleanup.RedisCleaner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Customer 支付密码 Redis 失败计数和锁定集成测试。 */
@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
class CustomerPaymentPasswordCacheIT {
    private static final Duration FAILURE_TTL = Duration.ofMinutes(30);

    /** Customer 测试数据持久化依赖。 */
    @Autowired
    private CustomerDao customerDao;

    /** Customer 支付密码被测服务。 */
    @Autowired
    private CustomerPaymentPasswordService paymentPasswordService;

    /** Redis 结果验证依赖。 */
    @Autowired
    private StringRedisTemplate redisTemplate;

    /** Redis 清理依赖。 */
    @Autowired
    private RedisConnectionFactory connectionFactory;

    /** 数据库结果验证和测试数据清理依赖。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 支付密码写入事务控制依赖。 */
    @Autowired
    private PlatformTransactionManager transactionManager;

    /** 当前测试 Customer ID。 */
    private Long customerId;

    /** 每个测试前创建支付密码 Customer 并清空独占 Redis 数据库。 */
    @BeforeEach
    void setUp() {
        cleanRedis();
        CustomerBo customer = new CustomerBo();
        customer.setUserId(99501L);
        customer.setDialCode("234");
        customer.setPhone("8099500001");
        customer.setPassword("login-password-hash");
        customer.setPaymentPassword(new BCryptPasswordEncoder().encode("123456"));
        customer.setNickname("Payment Password Customer");
        customer.setStatus(true);
        customer.setInvitationCode("995001");
        customer.setRegIp("127.0.0.1");
        customerDao.insert(customer);
        customerId = customer.getId();
    }

    /** 每个测试后删除测试 Customer 并清空独占 Redis 数据库。 */
    @AfterEach
    void tearDown() {
        if (customerId != null) {
            jdbcTemplate.update("DELETE FROM nv_customer WHERE id = ?", customerId);
        }
        cleanRedis();
    }

    /** 第五次失败建立独立锁；锁有效时不验证密码，锁移除后成功验证才清理失败计数。 */
    @Test
    void verificationRenewsFailureTtlLocksAndClearsStateOnSuccess() {
        String failureKey = failureKey();
        String lockKey = lockKey();

        for (int attempt = 1; attempt < 5; attempt++) {
            assertThat(paymentPasswordService.verifyPaymentPassword(customerId, "000000"))
                    .isEqualTo(PasswordVerifyResult.INCORRECT);
            assertTtlNear(failureKey);
            assertThat(redisTemplate.hasKey(lockKey)).isFalse();
        }

        assertThat(paymentPasswordService.verifyPaymentPassword(customerId, "000000"))
                .isEqualTo(PasswordVerifyResult.LOCKED);
        assertTtlNear(failureKey);
        assertTtlNear(lockKey);
        customerDao.updateById(paymentPassword("invalid hash"));
        assertThat(paymentPasswordService.verifyPaymentPassword(customerId, "123456"))
                .isEqualTo(PasswordVerifyResult.LOCKED);

        // 模拟锁已到期后再次验证；这里由夹具解除锁，不是正确密码自动解锁。
        redisTemplate.delete(List.of(failureKey, lockKey));
        customerDao.updateById(paymentPassword(new BCryptPasswordEncoder().encode("123456")));
        assertThat(paymentPasswordService.verifyPaymentPassword(customerId, "000000"))
                .isEqualTo(PasswordVerifyResult.INCORRECT);
        assertThat(paymentPasswordService.verifyPaymentPassword(customerId, "123456"))
                .isEqualTo(PasswordVerifyResult.CORRECT);
        assertThat(redisTemplate.hasKey(failureKey)).isFalse();
        assertThat(redisTemplate.hasKey(lockKey)).isFalse();
    }

    /** 支付密码写入在提交后清理共享状态；回滚时不触发该清理。 */
    @Test
    void paymentPasswordWriteClearsRefilledStateAfterCommitButNotRollback() {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        String failureKey = failureKey();
        String lockKey = lockKey();

        setPaymentPasswordState(failureKey, lockKey);
        transactions.executeWithoutResult(status -> {
            paymentPasswordService.resetPaymentPassword(reset(customerId));
            // 模拟提交前仍有旧密码请求写入失败状态，提交回调应清掉这份状态。
            setPaymentPasswordState(failureKey, lockKey);
        });
        assertThat(redisTemplate.hasKey(failureKey)).isFalse();
        assertThat(redisTemplate.hasKey(lockKey)).isFalse();
        assertThat(paymentPasswordHash()).isNull();

        jdbcTemplate.update(
                "UPDATE nv_customer SET payment_password = ? WHERE id = ?",
                new BCryptPasswordEncoder().encode("123456"),
                customerId);
        setPaymentPasswordState(failureKey, lockKey);
        transactions.executeWithoutResult(status -> {
            paymentPasswordService.resetPaymentPassword(reset(customerId));
            setPaymentPasswordState(failureKey, lockKey);
            status.setRollbackOnly();
        });
        assertThat(redisTemplate.hasKey(failureKey)).isTrue();
        assertThat(redisTemplate.hasKey(lockKey)).isTrue();
        assertThat(new BCryptPasswordEncoder().matches("123456", paymentPasswordHash()))
                .isTrue();
    }

    /** 创建仅更新支付密码哈希的 Customer 记录。 */
    private CustomerBo paymentPassword(String paymentPassword) {
        CustomerBo customer = new CustomerBo();
        customer.setId(customerId);
        customer.setPaymentPassword(paymentPassword);
        return customer;
    }

    private CustomerPaymentPasswordResetDto reset(Long customerId) {
        CustomerPaymentPasswordResetDto dto = new CustomerPaymentPasswordResetDto();
        dto.setCustomerId(customerId);
        return dto;
    }

    /** 清空独占 Redis 数据库。 */
    private void cleanRedis() {
        new RedisCleaner(connectionFactory).flushDatabase();
    }

    /** 断言 Redis Key 的剩余时间接近三十分钟。 */
    private void assertTtlNear(String key) {
        Long ttl = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        assertThat(ttl).isNotNull();
        assertThat(ttl).isGreaterThan(Duration.ofMinutes(29).toSeconds());
        assertThat(ttl).isLessThanOrEqualTo(FAILURE_TTL.toSeconds());
    }

    /** 写入支付密码失败计数和锁定测试状态。 */
    private void setPaymentPasswordState(String failureKey, String lockKey) {
        redisTemplate.opsForValue().set(failureKey, "4", FAILURE_TTL);
        redisTemplate.opsForValue().set(lockKey, "1", FAILURE_TTL);
    }

    /** 查询当前测试 Customer 的支付密码哈希。 */
    private String paymentPasswordHash() {
        return jdbcTemplate.queryForObject(
                "SELECT payment_password FROM nv_customer WHERE id = ?",
                String.class,
                customerId);
    }

    /** 生成失败计数 Redis Key。 */
    private String failureKey() {
        return "customer:payment-password:failure:" + customerId;
    }

    /** 生成锁定 Redis Key。 */
    private String lockKey() {
        return "customer:payment-password:lock:" + customerId;
    }
}
