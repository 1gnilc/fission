package com.gnilc.fission.lottery.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gnilc.fission.lottery.dao.LotteryRoundDao;
import com.gnilc.fission.lottery.dao.LotteryNumberDao;
import com.gnilc.fission.lottery.dao.LotteryPrizeDao;
import com.gnilc.fission.lottery.dao.LotteryWinnerDao;
import com.gnilc.fission.lottery.entity.bo.LotteryNumberBo;
import com.gnilc.fission.lottery.entity.dto.LotteryParticipantQueryDto;
import com.gnilc.fission.lottery.entity.dto.LotteryNumberQueryDto;
import com.gnilc.fission.lottery.entity.vo.LotteryActivityVo;
import com.gnilc.fission.lottery.entity.vo.LotteryParticipantVo;
import com.gnilc.fission.lottery.entity.vo.LotteryPublicWinnerVo;
import com.gnilc.fission.utils.MaskUtils;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.lottery.entity.dto.LotteryEntryPageDto;
import com.gnilc.fission.lottery.entity.vo.LotteryEntryVo;
import com.gnilc.fission.lottery.entity.bo.LotteryRoundBo;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import com.gnilc.fission.lottery.entity.vo.LotteryPublishedVo;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.math.BigInteger;

@Service
public class LotteryQueryService {
    private final LotteryRoundDao roundDao;
    private final LotteryNumberDao numberDao;
    private final CustomerContextService customerContext;
    private final Clock clock;
    private final LotteryPrizeDao prizeDao;
    private final LotteryWinnerDao winnerDao;
    private final I18nMessageService messages;

    public LotteryQueryService(LotteryRoundDao roundDao, LotteryNumberDao numberDao,
            CustomerContextService customerContext, Clock clock, LotteryPrizeDao prizeDao,
            LotteryWinnerDao winnerDao, I18nMessageService messages) {
        this.roundDao = roundDao;
        this.numberDao = numberDao;
        this.customerContext = customerContext;
        this.clock = clock;
        this.prizeDao = prizeDao;
        this.winnerDao = winnerDao;
        this.messages = messages;
    }

    public PageResult<LotteryEntryVo> myEntries(LotteryEntryPageDto query) {
        return PageResult.of(numberDao.selectCustomerPage(query.getPage(),
                customerContext.requireCurrentCustomer().getId(), query, clock.instant()));
    }

    public PageResult<LotteryParticipantVo> participants(Long roundId, LotteryParticipantQueryDto query) {
        requireRound(roundId);
        Preconditions.checkArgument(query.getPhone() == null || query.getPhone().matches("[0-9]{0,15}"),
                messages.get("system.lottery.phone.invalid"));
        return PageResult.of(numberDao.selectParticipants(query.getPage(), roundId, query.getPhone()));
    }

    public PageResult<LotteryEntryVo> numbers(Long roundId, LotteryNumberQueryDto query) {
        requireRound(roundId);
        Preconditions.checkArgument(query.getCustomerId() != null && query.getCustomerId() > 0,
                messages.get("system.customer.selection.required"));
        LotteryEntryPageDto entries = new LotteryEntryPageDto();
        entries.setRoundId(roundId);
        return PageResult.of(numberDao.selectCustomerPage(query.getPage(), query.getCustomerId(), entries, clock.instant()));
    }

    public LotteryActivityVo current() {
        LotteryRoundBo round = roundDao.selectOne(new LambdaQueryWrapper<LotteryRoundBo>()
                .eq(LotteryRoundBo::getActivityStatus, LotteryActivityStatus.ENABLED)
                .ne(LotteryRoundBo::getProgressStatus, LotteryProgressStatus.SETTLED)
                .gt(LotteryRoundBo::getDrawTime, clock.instant())
                .orderByAsc(LotteryRoundBo::getStartTime, LotteryRoundBo::getId).last("LIMIT 1"));
        if (round == null) {
            return null;
        }
        LotteryActivityVo result = new LotteryActivityVo();
        BeanUtils.copyProperties(round, result);
        result.setPrizes(prizeDao.list(round.getId()));
        long actual = numberDao.selectCount(new LambdaQueryWrapper<LotteryNumberBo>()
                .eq(LotteryNumberBo::getRoundId, round.getId()).isNotNull(LotteryNumberBo::getCustomerId));
        result.setEntryCount(BigInteger.valueOf(actual).add(BigInteger.valueOf(round.getVirtualEntryCount())).toString());
        return result;
    }

    public LotteryPublishedVo published() {
        LotteryRoundBo round = roundDao.selectOne(new LambdaQueryWrapper<LotteryRoundBo>()
                .eq(LotteryRoundBo::getProgressStatus, LotteryProgressStatus.SETTLED)
                .orderByDesc(LotteryRoundBo::getDrawTime, LotteryRoundBo::getId)
                .last("LIMIT 1"));
        if (round == null || round.getActivityStatus() == LotteryActivityStatus.DISABLED) {
            return null;
        }
        LotteryPublishedVo result = new LotteryPublishedVo();
        BeanUtils.copyProperties(round, result);
        result.setWinners(winnerDao.list(round.getId()).stream().map(winner -> {
            LotteryPublicWinnerVo item = new LotteryPublicWinnerVo();
            BeanUtils.copyProperties(winner, item);
            item.setPhone(MaskUtils.maskPhone(winner.getDialCode(), winner.getPhone()));
            return item;
        }).toList());
        return result;
    }

    private void requireRound(Long id) {
        Preconditions.checkCondition(id != null && roundDao.selectById(id) != null,
                messages.get("system.lottery.round.notFound"));
    }
}
