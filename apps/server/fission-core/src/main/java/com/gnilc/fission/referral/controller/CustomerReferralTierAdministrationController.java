package com.gnilc.fission.referral.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.referral.entity.dto.CustomerReferralTierDto;
import com.gnilc.fission.referral.service.ReferralTierService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin Customer Referral Tier 专用操作 API。 */
@RestController
@RequestMapping("/customer-referral-tier")
public class CustomerReferralTierAdministrationController {
    private final ReferralTierService referralTierService;

    public CustomerReferralTierAdministrationController(
            ReferralTierService referralTierService) {
        this.referralTierService = referralTierService;
    }

    @PostMapping("/update/{customerId}")
    public R<?> updateTier(
            @PathVariable("customerId") Long customerId,
            @RequestBody CustomerReferralTierDto dto) {
        referralTierService.setCustomerTier(customerId, dto);
        return R.success();
    }

    @PostMapping("/automatic/{customerId}")
    public R<?> enableAutomaticTier(@PathVariable("customerId") Long customerId) {
        referralTierService.enableAutomaticTier(customerId);
        return R.success();
    }
}
