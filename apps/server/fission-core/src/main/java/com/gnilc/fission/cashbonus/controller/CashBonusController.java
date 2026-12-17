package com.gnilc.fission.cashbonus.controller;

import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusClaimDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusProgressDto;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusFriendVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusOfferVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusProgressVo;
import com.gnilc.fission.cashbonus.service.CashBonusService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/cash-bonus")
public class CashBonusController {
    private final CashBonusService bonuses;

    @PostMapping("/offer")
    public R<CashBonusOfferVo> offer() {
        return R.success(bonuses.offer());
    }

    @PostMapping("/progress")
    public R<CashBonusProgressVo> progress(@RequestBody(required = false) CashBonusProgressDto query) {
        return R.success(query != null && query.isCheckPayment() ? bonuses.checkPayment() : bonuses.progress());
    }

    @PostMapping("/join")
    public R<CashBonusProgressVo> join() {
        return R.success(bonuses.join());
    }

    @PostMapping("/friends/page")
    public R<PageResult<CashBonusFriendVo>> friends(@RequestBody PageParams query) {
        return R.success(bonuses.friends(query));
    }

    @PostMapping("/claim")
    public R<CashBonusProgressVo> claim(@RequestBody CashBonusClaimDto dto) {
        return R.success(bonuses.claim(dto.getSettingsFingerprint()));
    }
}
