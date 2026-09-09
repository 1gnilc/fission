package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.dto.CustomerBalanceAdjustmentDto;
import com.gnilc.fission.customer.entity.dto.CustomerDailyEarningRateDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordReplacementDto;
import com.gnilc.fission.customer.entity.dto.CustomerPageDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordResetDto;
import com.gnilc.fission.customer.entity.dto.CustomerProfileDto;
import com.gnilc.fission.customer.entity.dto.CustomerRealCustomerDto;
import com.gnilc.fission.customer.entity.dto.CustomerRegistrationDto;
import com.gnilc.fission.customer.entity.dto.CustomerStatusDto;
import com.gnilc.fission.customer.entity.vo.CustomerDetailVo;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerSummaryVo;
import com.gnilc.fission.customer.entity.vo.CustomerTokenVo;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class CustomerController {
    private static final String REFRESH_TOKEN_HEADER = "X-Refresh-Token";
    private final CustomerService customerService;
    private final CustomerPaymentPasswordService paymentPasswordService;

    public CustomerController(
            CustomerService customerService,
            CustomerPaymentPasswordService paymentPasswordService) {
        this.customerService = customerService;
        this.paymentPasswordService = paymentPasswordService;
    }

    /**
     * 注册受邀请的 Customer。
     *
     * @param dto Customer 注册输入
     * @return 成功响应
     */
    @PostMapping("/customer/register")
    public R<?> register(@RequestBody CustomerRegistrationDto dto) {
        customerService.register(dto);
        return R.success();
    }

    /**
     * 使用 Customer Phone Identity 建立 Session。
     *
     * @param dto Customer 登录凭据
     * @return Customer Token Pair
     */
    @PostMapping("/customer/login")
    public R<CustomerTokenVo> login(@RequestBody CustomerLoginDto dto) {
        return R.success(customerService.login(dto));
    }

    /**
     * 使用请求头中的 Refresh Token 轮换 Access Token。
     *
     * @param refreshToken {@value #REFRESH_TOKEN_HEADER} 请求头中的 Refresh Token
     * @return 更新后的 Customer Token Pair
     */
    @PostMapping("/customer/refresh")
    public R<CustomerTokenVo> refresh(
            @RequestHeader(value = REFRESH_TOKEN_HEADER, required = false) String refreshToken) {
        return R.success(customerService.refresh(refreshToken));
    }

    /**
     * 注销请求头中 Refresh Token 对应的 Customer Session。
     *
     * @param refreshToken {@value #REFRESH_TOKEN_HEADER} 请求头中的 Refresh Token
     * @return 成功响应
     */
    @PostMapping("/customer/logout")
    public R<?> logout(
            @RequestHeader(value = REFRESH_TOKEN_HEADER, required = false) String refreshToken) {
        customerService.logout(refreshToken);
        return R.success();
    }

    /**
     * 返回当前已认证 Customer 的公开资料。
     *
     * @return 当前 Customer 资料
     */
    @GetMapping("/customer/user-info")
    public R<CustomerInfoVo> getUserInfo() {
        return R.success(customerService.getUserInfo());
    }

    /** 更新当前 Customer Profile。 */
    @PostMapping("/customer/profile/update")
    public R<?> updateProfile(@RequestBody CustomerProfileDto dto) {
        customerService.updateProfile(dto);
        return R.success();
    }

    /** 修改当前 Customer 登录密码。 */
    @PostMapping("/customer/password/update")
    public R<?> changePassword(@RequestBody CustomerLoginPasswordChangeDto dto) {
        customerService.changePassword(dto);
        return R.success();
    }

    /** 修改或首次设置当前 Customer 支付密码。 */
    @PostMapping("/customer/payment-password/update")
    public R<?> changePaymentPassword(@RequestBody CustomerPaymentPasswordChangeDto dto) {
        paymentPasswordService.changePaymentPassword(dto);
        return R.success();
    }

    /** 分页查询 Customer 摘要。 */
    @PostMapping("/customer/page")
    public R<PageResult<CustomerSummaryVo>> getCustomerPage(
            @RequestBody CustomerPageDto dto) {
        return R.success(customerService.getCustomerPage(dto));
    }

    /** 查询指定 Customer 详情。 */
    @GetMapping("/customer/info/{id}")
    public R<CustomerDetailVo> getCustomerInfo(@PathVariable("id") Long id) {
        return R.success(customerService.getCustomerInfo(id));
    }

    /** 替换指定 Customer 登录密码。 */
    @PostMapping("/customer/password/replace")
    public R<?> replacePassword(@RequestBody CustomerLoginPasswordReplacementDto dto) {
        customerService.replacePassword(dto);
        return R.success();
    }

    /** 将指定 Customer 支付密码重置为未设置状态。 */
    @PostMapping("/customer/payment-password/reset")
    public R<?> resetPaymentPassword(@RequestBody CustomerPaymentPasswordResetDto dto) {
        paymentPasswordService.resetPaymentPassword(dto);
        return R.success();
    }

    /** 更新指定 Customer Account Status。 */
    @PostMapping("/customer/status/update")
    public R<?> updateStatus(@RequestBody CustomerStatusDto dto) {
        customerService.updateStatus(dto);
        return R.success();
    }

    /** 更新指定 Customer 是否参与运营统计。 */
    @PostMapping("/customer/real-customer/update")
    public R<?> updateRealCustomer(@RequestBody CustomerRealCustomerDto dto) {
        customerService.updateRealCustomer(dto);
        return R.success();
    }

    /** 设置或清空指定 Customer 的 Daily Earning Rate Override。 */
    @PostMapping("/customer/daily-earning-rate/update")
    public R<?> updateDailyEarningRateOverride(
            @RequestBody CustomerDailyEarningRateDto dto) {
        customerService.updateDailyEarningRateOverride(dto);
        return R.success();
    }

    /** 以 Company Reward 增加指定 Customer 的可用余额。 */
    @PostMapping("/customer/balance/add")
    public R<?> addBalance(@RequestBody CustomerBalanceAdjustmentDto dto) {
        customerService.addBalance(dto);
        return R.success();
    }

    /** 以 Penalty 扣减指定 Customer 的可用余额。 */
    @PostMapping("/customer/balance/deduct")
    public R<?> deductBalance(@RequestBody CustomerBalanceAdjustmentDto dto) {
        customerService.deductBalance(dto);
        return R.success();
    }
}
