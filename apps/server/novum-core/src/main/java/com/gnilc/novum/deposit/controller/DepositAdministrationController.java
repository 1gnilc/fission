package com.gnilc.novum.deposit.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.deposit.entity.dto.DepositAmountOptionDto;
import com.gnilc.novum.deposit.entity.dto.DepositChannelDto;
import com.gnilc.novum.deposit.entity.vo.DepositAmountOptionVo;
import com.gnilc.novum.deposit.entity.vo.DepositChannelVo;
import com.gnilc.novum.deposit.service.DepositAmountOptionService;
import com.gnilc.novum.deposit.service.DepositChannelService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin Deposit 配置 API。 */
@RestController
@RequestMapping
public class DepositAdministrationController {
    private final DepositChannelService depositChannelService;
    private final DepositAmountOptionService depositAmountOptionService;

    public DepositAdministrationController(
            DepositChannelService depositChannelService,
            DepositAmountOptionService depositAmountOptionService) {
        this.depositChannelService = depositChannelService;
        this.depositAmountOptionService = depositAmountOptionService;
    }

    @PostMapping("/deposit-channel/list")
    public R<List<DepositChannelVo>> getChannelList() {
        return R.success(depositChannelService.getList());
    }

    @PostMapping("/deposit-channel/info/{channelId}")
    public R<DepositChannelVo> getChannelDetail(
            @PathVariable("channelId") Long channelId) {
        return R.success(depositChannelService.getDetail(channelId));
    }

    @PostMapping("/deposit-channel/create")
    public R<Long> createChannel(@RequestBody DepositChannelDto dto) {
        return R.success(depositChannelService.create(dto));
    }

    @PostMapping("/deposit-channel/update/{channelId}")
    public R<?> updateChannel(
            @PathVariable("channelId") Long channelId,
            @RequestBody DepositChannelDto dto) {
        depositChannelService.update(channelId, dto);
        return R.success();
    }

    @PostMapping("/deposit-channel/remove/{channelId}")
    public R<?> removeChannel(@PathVariable("channelId") Long channelId) {
        depositChannelService.remove(channelId);
        return R.success();
    }

    @PostMapping("/deposit-amount-option/list")
    public R<List<DepositAmountOptionVo>> getAmountOptionList() {
        return R.success(depositAmountOptionService.getList());
    }

    @PostMapping("/deposit-amount-option/create")
    public R<Long> createAmountOption(@RequestBody DepositAmountOptionDto dto) {
        return R.success(depositAmountOptionService.create(dto));
    }

    @PostMapping("/deposit-amount-option/update/{optionId}")
    public R<?> updateAmountOption(
            @PathVariable("optionId") Long optionId,
            @RequestBody DepositAmountOptionDto dto) {
        depositAmountOptionService.update(optionId, dto);
        return R.success();
    }

    @PostMapping("/deposit-amount-option/remove/{optionId}")
    public R<?> removeAmountOption(@PathVariable("optionId") Long optionId) {
        depositAmountOptionService.remove(optionId);
        return R.success();
    }
}
