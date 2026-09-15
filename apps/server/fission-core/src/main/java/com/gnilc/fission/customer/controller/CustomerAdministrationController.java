package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.dto.CustomerBalanceAdjustmentDto;
import com.gnilc.fission.customer.entity.dto.CustomerAgentDto;
import com.gnilc.fission.customer.entity.dto.CustomerDailyEarningRateDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordReplacementDto;
import com.gnilc.fission.customer.entity.dto.CustomerPageDto;
import com.gnilc.fission.customer.entity.dto.CustomerRealCustomerDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordResetDto;
import com.gnilc.fission.customer.entity.dto.CustomerStatusDto;
import com.gnilc.fission.customer.entity.vo.CustomerDetailVo;
import com.gnilc.fission.customer.entity.vo.CustomerSummaryVo;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Administration API。 */
@RestController
@RequestMapping("/customer")
public class CustomerAdministrationController {
    private final CustomerService customerService;
    private final CustomerPaymentPasswordService paymentPasswordService;

    /** 创建 Customer Administration Controller。 */
    public CustomerAdministrationController(
            CustomerService customerService,
            CustomerPaymentPasswordService paymentPasswordService) {
        this.customerService = customerService;
        this.paymentPasswordService = paymentPasswordService;
    }

    /** 分页查询 Customer 摘要。 */
    @PostMapping("/page")
    public R<PageResult<CustomerSummaryVo>> getCustomerPage(
            @RequestBody CustomerPageDto dto) {
        return R.success(customerService.getCustomerPage(dto));
    }

    /** 查询指定 Customer 详情。 */
    @GetMapping("/info/{id}")
    public R<CustomerDetailVo> getCustomerInfo(@PathVariable("id") Long id) {
        return R.success(customerService.getCustomerInfo(id));
    }

    /** 替换指定 Customer 登录密码。 */
    @PostMapping("/password/replace")
    public R<?> replacePassword(@RequestBody CustomerLoginPasswordReplacementDto dto) {
        customerService.replacePassword(dto);
        return R.success();
    }

    /** 将指定 Customer 支付密码重置为未设置状态。 */
    @PostMapping("/payment-password/reset")
    public R<?> resetPaymentPassword(@RequestBody CustomerPaymentPasswordResetDto dto) {
        paymentPasswordService.resetPaymentPassword(dto);
        return R.success();
    }

    /** 更新指定 Customer Account Status。 */
    @PostMapping("/status/update")
    public R<?> updateStatus(@RequestBody CustomerStatusDto dto) {
        customerService.updateStatus(dto);
        return R.success();
    }

    /** 更新指定 Customer 是否参与运营统计。 */
    @PostMapping("/real-customer/update")
    public R<?> updateRealCustomer(@RequestBody CustomerRealCustomerDto dto) {
        customerService.updateRealCustomer(dto);
        return R.success();
    }

    /** 更新指定 Customer Agent Classification。 */
    @PostMapping("/agent/update")
    public R<?> updateAgent(@RequestBody CustomerAgentDto dto) {
        customerService.updateAgent(dto);
        return R.success();
    }

    /** 设置或清空指定 Customer 的 Daily Earning Rate Override。 */
    @PostMapping("/daily-earning-rate/update")
    public R<?> updateDailyEarningRateOverride(
            @RequestBody CustomerDailyEarningRateDto dto) {
        customerService.updateDailyEarningRateOverride(dto);
        return R.success();
    }

    /** 以 Company Reward 增加指定 Customer 的可用余额。 */
    @PostMapping("/balance/add")
    public R<?> addBalance(@RequestBody CustomerBalanceAdjustmentDto dto) {
        customerService.addBalance(dto);
        return R.success();
    }

    /** 以 Penalty 扣减指定 Customer 的可用余额。 */
    @PostMapping("/balance/deduct")
    public R<?> deductBalance(@RequestBody CustomerBalanceAdjustmentDto dto) {
        customerService.deductBalance(dto);
        return R.success();
    }
}
