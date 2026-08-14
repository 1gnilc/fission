package com.gnilc.novum.referral.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.referral.entity.dto.ReferralTierGroupDto;
import com.gnilc.novum.referral.entity.vo.ReferralTierVo;
import com.gnilc.novum.referral.service.ReferralTierService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Referral Tier rules 与 Admin 固定组管理 API。 */
@RestController
@RequestMapping("/referral-tier")
public class ReferralTierController {
    private final ReferralTierService referralTierService;

    public ReferralTierController(ReferralTierService referralTierService) {
        this.referralTierService = referralTierService;
    }

    @PostMapping("/rules")
    public R<List<ReferralTierVo>> getRules() {
        return R.success(referralTierService.getTierRules());
    }

    @PostMapping("/update")
    public R<?> updateGroup(@RequestBody ReferralTierGroupDto dto) {
        referralTierService.updateGroup(dto);
        return R.success();
    }
}
