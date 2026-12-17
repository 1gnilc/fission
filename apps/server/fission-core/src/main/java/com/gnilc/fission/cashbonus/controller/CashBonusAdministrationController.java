package com.gnilc.fission.cashbonus.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusFriendPageDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusParticipantPageDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusRewardPageDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusSettingsDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusStatisticsDto;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusAdminFriendVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusEstimateVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusParticipantVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusRewardVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusSettingsVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusStatisticsVo;
import com.gnilc.fission.cashbonus.service.CashBonusAdministrationService;
import com.gnilc.fission.cashbonus.service.CashBonusSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/cash-bonus-admin")
public class CashBonusAdministrationController {
    private final CashBonusSettingsService settings;
    private final CashBonusAdministrationService administration;

    @PostMapping("/settings")
    public R<CashBonusSettingsVo> settings() {
        return R.success(settings.current());
    }

    @PostMapping("/settings/update")
    public R<?> update(@RequestBody CashBonusSettingsDto draft) {
        settings.update(draft);
        return R.success();
    }

    @PostMapping("/estimate")
    public R<CashBonusEstimateVo> estimate(@RequestBody CashBonusSettingsDto draft) {
        return R.success(administration.estimate(draft));
    }

    @PostMapping("/statistics")
    public R<CashBonusStatisticsVo> statistics(@RequestBody CashBonusStatisticsDto query) {
        return R.success(administration.statistics(query.getTimezone()));
    }

    @PostMapping("/participants/page")
    public R<PageResult<CashBonusParticipantVo>> participants(@RequestBody CashBonusParticipantPageDto query) {
        return R.success(administration.participants(query));
    }

    @PostMapping("/participants/export")
    public R<PageResult<CashBonusParticipantVo>> exportParticipants(@RequestBody CashBonusParticipantPageDto query) {
        return R.success(administration.participants(query));
    }

    @PostMapping("/participants/detail/{customerId}")
    public R<CashBonusParticipantVo> detail(@PathVariable("customerId") Long customerId) {
        return R.success(administration.detail(customerId));
    }

    @PostMapping("/participants/friends/page")
    public R<PageResult<CashBonusAdminFriendVo>> friends(@RequestBody CashBonusFriendPageDto query) {
        return R.success(administration.friends(query));
    }

    @PostMapping("/rewards/page")
    public R<PageResult<CashBonusRewardVo>> rewards(@RequestBody CashBonusRewardPageDto query) {
        return R.success(administration.rewards(query));
    }

    @PostMapping("/rewards/export")
    public R<PageResult<CashBonusRewardVo>> exportRewards(@RequestBody CashBonusRewardPageDto query) {
        return R.success(administration.rewards(query));
    }
}
