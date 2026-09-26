package com.gnilc.fission.lottery.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.lottery.entity.dto.LotteryRoundDto;
import com.gnilc.fission.lottery.entity.dto.LotteryRoundPageDto;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import com.gnilc.fission.lottery.entity.vo.LotteryRoundVo;
import com.gnilc.fission.lottery.service.LotteryAdministrationService;
import com.gnilc.fission.lottery.service.LotteryWinnerService;
import com.gnilc.fission.lottery.service.LotteryQueryService;
import com.gnilc.fission.lottery.entity.dto.LotteryWinnersDto;
import com.gnilc.fission.lottery.entity.dto.LotteryParticipantQueryDto;
import com.gnilc.fission.lottery.entity.dto.LotteryNumberQueryDto;
import com.gnilc.fission.lottery.entity.vo.LotteryParticipantVo;
import com.gnilc.fission.lottery.entity.vo.LotteryEntryVo;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lottery-admin")
public class LotteryAdministrationController {
    private final LotteryAdministrationService administration;
    private final LotteryWinnerService winners;
    private final LotteryQueryService queries;

    public LotteryAdministrationController(LotteryAdministrationService administration,
            LotteryWinnerService winners, LotteryQueryService queries) {
        this.administration = administration;
        this.winners = winners;
        this.queries = queries;
    }

    @PostMapping("/page")
    public R<PageResult<LotteryRoundVo>> page(@RequestBody LotteryRoundPageDto dto) {
        return R.success(administration.page(dto));
    }

    @PostMapping("/info/{id}")
    public R<LotteryRoundVo> detail(@PathVariable("id") Long id) {
        return R.success(administration.detail(id));
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody LotteryRoundDto dto) {
        return R.success(administration.create(dto));
    }

    @PostMapping("/update/{id}")
    public R<?> update(@PathVariable("id") Long id, @RequestBody LotteryRoundDto dto) {
        administration.update(id, dto);
        return R.success();
    }

    @PostMapping("/enable/{id}")
    public R<?> enable(@PathVariable("id") Long id) {
        administration.setActivityStatus(id, LotteryActivityStatus.ENABLED);
        return R.success();
    }

    @PostMapping("/disable/{id}")
    public R<?> disable(@PathVariable("id") Long id) {
        administration.setActivityStatus(id, LotteryActivityStatus.DISABLED);
        return R.success();
    }

    @PostMapping("/winners/{id}")
    public R<?> saveWinners(@PathVariable("id") Long id, @RequestBody LotteryWinnersDto dto) {
        winners.save(id, dto);
        return R.success();
    }

    @PostMapping("/participants/{id}")
    public R<PageResult<LotteryParticipantVo>> participants(@PathVariable("id") Long id,
            @RequestBody LotteryParticipantQueryDto query) {
        return R.success(queries.participants(id, query));
    }

    @PostMapping("/numbers/{id}")
    public R<PageResult<LotteryEntryVo>> numbers(@PathVariable("id") Long id,
            @RequestBody LotteryNumberQueryDto query) {
        return R.success(queries.numbers(id, query));
    }
}
