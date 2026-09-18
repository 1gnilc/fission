package com.gnilc.fission.customer.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordResetDto;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

/** Customer 支付密码及共享失败和锁定状态。 */
@Service
@Slf4j
public class CustomerPaymentPasswordService {
    private static final Pattern PAYMENT_PASSWORD_PATTERN = Pattern.compile("[0-9]{6}");
    private static final Duration FAILURE_TTL = Duration.ofMinutes(30);
    private static final int MAX_FAILURES = 5;
    private static final String FAILURE_KEY_PREFIX = "customer:payment-password:failure:";
    private static final String LOCK_KEY_PREFIX = "customer:payment-password:lock:";
    // 计数、续期和第五次失败锁定必须在 Redis 中原子完成；已有锁不能被新的验证过程解除。
    private static final DefaultRedisScript<Long> RECORD_FAILURE_SCRIPT =
            new DefaultRedisScript<>("""
                    if redis.call('EXISTS', KEYS[2]) == 1 then
                        return -1
                    end
                    local failures = redis.call('INCR', KEYS[1])
                    redis.call('EXPIRE', KEYS[1], ARGV[1])
                    if failures >= tonumber(ARGV[2]) then
                        redis.call('SET', KEYS[2], '1', 'EX', ARGV[1])
                    end
                    return failures
                    """, Long.class);
    // BCrypt 校验成功后再次检查锁，防止并发失败刚建立的锁被成功请求清掉。
    private static final DefaultRedisScript<Long> CLEAR_VERIFIED_STATE_SCRIPT =
            new DefaultRedisScript<>("""
                    if redis.call('EXISTS', KEYS[2]) == 1 then
                        return 0
                    end
                    redis.call('DEL', KEYS[1])
                    return 1
                    """, Long.class);

    private final CustomerDao customerDao;
    private final CustomerLoginPasswordService customerLoginPasswordService;
    private final CustomerContextService customerContextService;
    private final StringRedisTemplate redisTemplate;
    private final I18nMessageService i18nMessageService;

    /** 创建 Customer 支付密码服务。 */
    public CustomerPaymentPasswordService(
            CustomerDao customerDao,
            CustomerLoginPasswordService customerLoginPasswordService,
            CustomerContextService customerContextService,
            StringRedisTemplate redisTemplate,
            I18nMessageService i18nMessageService) {
        this.customerDao = customerDao;
        this.customerLoginPasswordService = customerLoginPasswordService;
        this.customerContextService = customerContextService;
        this.redisTemplate = redisTemplate;
        this.i18nMessageService = i18nMessageService;
    }

    /** 修改或首次设置当前 Customer 支付密码。 */
    @Transactional
    public void changePaymentPassword(CustomerPaymentPasswordChangeDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.paymentPassword.change.required"));
        validate(dto.getNewPassword());
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        if (StringUtils.isNotBlank(customer.getPaymentPassword())) {
            Preconditions.checkArgument(dto.getCurrentPassword() != null,
                    i18nMessageService.get("system.customer.paymentPassword.current.required"));
            PasswordVerifyResult result = verify(customer, dto.getCurrentPassword());
            Preconditions.checkCondition(result != PasswordVerifyResult.LOCKED,
                    i18nMessageService.get("system.customer.paymentPassword.locked"));
            Preconditions.checkArgument(result == PasswordVerifyResult.CORRECT,
                    i18nMessageService.get("system.customer.paymentPassword.current.incorrect"));
        }
        Preconditions.checkError(updatePaymentPassword(
                        customer.getId(), customerLoginPasswordService.encode(dto.getNewPassword())),
                i18nMessageService.get("system.customer.paymentPassword.update.failed"));
        clearStateForWrite(customer.getId());
    }

    /** 将指定 Customer 支付密码重置为未设置状态。 */
    @Transactional
    public void resetPaymentPassword(CustomerPaymentPasswordResetDto dto) {
        Long customerId = dto == null ? null : dto.getCustomerId();
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        Preconditions.checkError(updatePaymentPassword(customer.getId(), null),
                i18nMessageService.get("system.customer.paymentPassword.reset.failed"));
        clearStateForWrite(customer.getId());
    }

    /**
     * 验证指定客户的支付密码，失败次数由该客户的所有会话共享。
     * 未设置密码返回 INCORRECT；锁定期间返回 LOCKED，正确密码也不解除现存锁。
     */
    public PasswordVerifyResult verifyPaymentPassword(Long customerId, String paymentPassword) {
        return verify(customerContextService.requireCustomer(customerId), paymentPassword);
    }

    private PasswordVerifyResult verify(CustomerBo customer, String paymentPassword) {
        if (StringUtils.isBlank(customer.getPaymentPassword())) {
            return PasswordVerifyResult.INCORRECT;
        }
        String failureKey = failureKey(customer.getId());
        String lockKey = lockKey(customer.getId());
        if (Boolean.TRUE.equals(redisTemplate.hasKey(lockKey))) {
            return PasswordVerifyResult.LOCKED;
        }
        if (paymentPassword != null
                && customerLoginPasswordService.matches(paymentPassword, customer.getPaymentPassword())) {
            Long cleared = redisTemplate.execute(
                    CLEAR_VERIFIED_STATE_SCRIPT, List.of(failureKey, lockKey));
            return Long.valueOf(1L).equals(cleared)
                    ? PasswordVerifyResult.CORRECT
                    : PasswordVerifyResult.LOCKED;
        }
        Long failures = redisTemplate.execute(
                RECORD_FAILURE_SCRIPT,
                List.of(failureKey, lockKey),
                Long.toString(FAILURE_TTL.toSeconds()),
                Integer.toString(MAX_FAILURES));
        return failures != null && (failures < 0 || failures >= MAX_FAILURES)
                ? PasswordVerifyResult.LOCKED
                : PasswordVerifyResult.INCORRECT;
    }

    private void validate(String paymentPassword) {
        Preconditions.checkArgument(paymentPassword != null
                        && PAYMENT_PASSWORD_PATTERN.matcher(paymentPassword).matches(),
                i18nMessageService.get("system.customer.paymentPassword.invalid"));
    }

    private boolean updatePaymentPassword(Long customerId, String paymentPassword) {
        return customerDao.update(null, new LambdaUpdateWrapper<CustomerBo>()
                .set(CustomerBo::getPaymentPassword, paymentPassword)
                .eq(CustomerBo::getId, customerId)) == 1;
    }

    /** 有事务时提交成功后清理旧密码的共享状态，无事务时立即清理；提交后的 Redis 故障不能回滚已保存的密码。 */
    private void clearStateForWrite(Long customerId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            try {
                                clearState(customerId);
                            } catch (RuntimeException exception) {
                                log.error(
                                        "Customer payment password state cleanup failed after commit for customer {}",
                                        customerId,
                                        exception);
                            }
                        }
                    });
            return;
        }
        clearState(customerId);
    }

    private void clearState(Long customerId) {
        redisTemplate.delete(List.of(failureKey(customerId), lockKey(customerId)));
    }

    private String failureKey(Long customerId) {
        return FAILURE_KEY_PREFIX + customerId;
    }

    private String lockKey(Long customerId) {
        return LOCK_KEY_PREFIX + customerId;
    }
}
