package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.dto.CustomerLoginDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerProfileDto;
import com.gnilc.fission.customer.entity.dto.CustomerRegistrationDto;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerTokenVo;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer 会话与自助 API。
 */
@RestController
@RequestMapping("/customer")
public class CustomerController {
    private static final String REFRESH_TOKEN_HEADER = "X-Refresh-Token";

    private final CustomerService customerService;
    private final CustomerPaymentPasswordService paymentPasswordService;

    /** 创建 Customer API Controller。 */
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
    @PostMapping("/register")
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
    @PostMapping("/login")
    public R<CustomerTokenVo> login(@RequestBody CustomerLoginDto dto) {
        return R.success(customerService.login(dto));
    }

    /**
     * 使用请求头中的 Refresh Token 轮换 Access Token。
     *
     * @param refreshToken {@value #REFRESH_TOKEN_HEADER} 请求头中的 Refresh Token
     * @return 更新后的 Customer Token Pair
     */
    @PostMapping("/refresh")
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
    @PostMapping("/logout")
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
    @GetMapping("/user-info")
    public R<CustomerInfoVo> getUserInfo() {
        return R.success(customerService.getUserInfo());
    }

    /** 更新当前 Customer Profile。 */
    @PostMapping("/profile/update")
    public R<?> updateProfile(@RequestBody CustomerProfileDto dto) {
        customerService.updateProfile(dto);
        return R.success();
    }

    /** 修改当前 Customer 登录密码。 */
    @PostMapping("/password/update")
    public R<?> changePassword(@RequestBody CustomerLoginPasswordChangeDto dto) {
        customerService.changePassword(dto);
        return R.success();
    }

    /** 修改或首次设置当前 Customer 支付密码。 */
    @PostMapping("/payment-password/update")
    public R<?> changePaymentPassword(@RequestBody CustomerPaymentPasswordChangeDto dto) {
        paymentPasswordService.changePaymentPassword(dto);
        return R.success();
    }
}
