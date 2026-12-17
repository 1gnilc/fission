package com.gnilc.fission.customer.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 将可信 Access Identity 解析为 Customer，并统一执行 Customer 查询前置校验。 */
@Service
public class CustomerContextService {
    private final CustomerDao customerDao;
    private final UserContextService userContextService;
    private final I18nMessageService i18nMessageService;

    /** 创建 Customer 上下文服务。 */
    public CustomerContextService(
            CustomerDao customerDao,
            UserContextService userContextService,
            I18nMessageService i18nMessageService) {
        this.customerDao = customerDao;
        this.userContextService = userContextService;
        this.i18nMessageService = i18nMessageService;
    }

    /** 获取当前 Access Identity 对应的已启用 Customer。 */
    public CustomerBo requireCurrentCustomer() {
        return requireCurrentCustomer(false);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public CustomerBo requireCurrentCustomerForUpdate() {
        return requireCurrentCustomer(true);
    }

    private CustomerBo requireCurrentCustomer(boolean lock) {
        CustomerBo customer = findCurrentCustomer(lock);
        Preconditions.checkCondition(customer != null,
                i18nMessageService.get("system.customer.notFound"));
        return customer;
    }

    /** 查询当前已启用 Customer；Access Identity 尚未绑定 Customer 时返回 {@code null}。 */
    public CustomerBo findCurrentCustomer() {
        return findCurrentCustomer(false);
    }

    private CustomerBo findCurrentCustomer(boolean lock) {
        CustomerBo customer = customerDao.selectOne(new LambdaQueryWrapper<CustomerBo>()
                .eq(CustomerBo::getUserId, userContextService.getUserId())
                .last(lock, "FOR UPDATE"));
        Preconditions.checkCondition(customer == null || Boolean.TRUE.equals(customer.getStatus()),
                i18nMessageService.get("system.customer.login.disabled"));
        return customer;
    }

    /** 查询可选的当前 Customer；匿名或非 Customer 身份返回 {@code null}。 */
    public CustomerBo findCurrentCustomerIfAuthenticated() {
        Long userId = userContextService.findUserId();
        if (userId == null) {
            return null;
        }
        CustomerBo customer = customerDao.selectOne(new LambdaQueryWrapper<CustomerBo>()
                .eq(CustomerBo::getUserId, userId));
        Preconditions.checkCondition(customer == null || Boolean.TRUE.equals(customer.getStatus()),
                i18nMessageService.get("system.customer.login.disabled"));
        return customer;
    }

    /** 获取指定 Customer，不存在时抛出业务异常。 */
    public CustomerBo requireCustomer(Long customerId) {
        Preconditions.checkArgument(customerId != null && customerId > 0,
                i18nMessageService.get("system.customer.selection.required"));
        CustomerBo customer = customerDao.selectById(customerId);
        Preconditions.checkCondition(customer != null,
                i18nMessageService.get("system.customer.notFound"));
        return customer;
    }
}
