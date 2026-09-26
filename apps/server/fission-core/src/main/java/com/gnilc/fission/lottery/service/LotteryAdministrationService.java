package com.gnilc.fission.lottery.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.lottery.dao.LotteryPrizeDao;
import com.gnilc.fission.lottery.dao.LotteryRoundDao;
import com.gnilc.fission.lottery.dao.LotteryWinnerDao;
import com.gnilc.fission.lottery.dao.LotteryNumberDao;
import com.gnilc.fission.lottery.entity.bo.LotteryNumberBo;
import com.gnilc.fission.lottery.entity.bo.LotteryRoundBo;
import com.gnilc.fission.lottery.entity.dto.LotteryPrizeDto;
import com.gnilc.fission.lottery.entity.dto.LotteryRoundDto;
import com.gnilc.fission.lottery.entity.dto.LotteryRoundPageDto;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import com.gnilc.fission.lottery.entity.vo.LotteryRoundVo;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import com.gnilc.fission.utils.DecimalRules;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.HashSet;
import java.util.Set;

@Service
public class LotteryAdministrationService {
    public static final int PRIZE_TIER_COUNT = 10;
    private final LotteryRoundDao roundDao;
    private final LotteryPrizeDao prizeDao;
    private final LotteryWinnerDao winnerDao;
    private final LotteryNumberDao numberDao;
    private final LotteryScheduleLock scheduleLock;
    private final I18nMessageService messages;
    private final Clock clock;

    public LotteryAdministrationService(LotteryRoundDao roundDao, LotteryPrizeDao prizeDao,
            LotteryWinnerDao winnerDao, LotteryNumberDao numberDao,
            LotteryScheduleLock scheduleLock, I18nMessageService messages, Clock clock) {
        this.roundDao = roundDao;
        this.prizeDao = prizeDao;
        this.winnerDao = winnerDao;
        this.numberDao = numberDao;
        this.scheduleLock = scheduleLock;
        this.messages = messages;
        this.clock = clock;
    }

    public PageResult<LotteryRoundVo> page(LotteryRoundPageDto query) {
        IPage<LotteryRoundBo> page = roundDao.selectPage(query.getPage(),
                new LambdaQueryWrapper<LotteryRoundBo>()
                        .like(query.getName() != null && !query.getName().isEmpty(), LotteryRoundBo::getName, query.getName())
                        .eq(query.getProgressStatus() != null, LotteryRoundBo::getProgressStatus, query.getProgressStatus())
                        .eq(query.getActivityStatus() != null, LotteryRoundBo::getActivityStatus, query.getActivityStatus())
                        .orderByDesc(LotteryRoundBo::getStartTime, LotteryRoundBo::getId));
        return PageResult.of(page, page.getRecords().stream().map(this::toVo).toList());
    }

    public LotteryRoundVo detail(Long id) {
        LotteryRoundVo result = toVo(requireRound(id));
        result.setPrizes(prizeDao.list(id));
        result.setWinners(winnerDao.list(id));
        result.setActualEntryCount(numberDao.selectCount(new LambdaQueryWrapper<LotteryNumberBo>()
                .eq(LotteryNumberBo::getRoundId, id).isNotNull(LotteryNumberBo::getCustomerId)));
        return result;
    }

    @Transactional
    public Long create(LotteryRoundDto dto) {
        validate(dto);
        scheduleLock.acquire();
        requireNoOverlap(null, dto);
        LotteryRoundBo round = new LotteryRoundBo();
        BeanUtils.copyProperties(dto, round);
        round.setProgressStatus(LotteryProgressStatus.NOT_STARTED);
        round.setActivityStatus(LotteryActivityStatus.DISABLED);
        roundDao.insert(round);
        savePrizes(round.getId(), dto);
        return round.getId();
    }

    @Transactional
    public void update(Long id, LotteryRoundDto dto) {
        validate(dto);
        scheduleLock.acquire();
        LotteryRoundBo round = requireRound(id);
        Preconditions.checkCondition(round.getProgressStatus() != LotteryProgressStatus.SETTLED,
                messages.get("system.lottery.settled"));
        Preconditions.checkCondition(round.getProgressStatus() == LotteryProgressStatus.NOT_STARTED
                        || (round.getStartTime().equals(dto.getStartTime()) && round.getDrawTime().equals(dto.getDrawTime())),
                messages.get("system.lottery.time.locked"));
        requireNoOverlap(id, dto);
        var winners = winnerDao.list(id);
        Preconditions.checkCondition(dto.getPrizes().stream().allMatch(prize -> winners.stream()
                        .filter(winner -> winner.getTier().equals(prize.getTier())).count() <= prize.getSlotCount()),
                messages.get("system.lottery.slots.exceeded"));
        if (!clock.instant().isBefore(round.getDrawTime())) {
            var existing = prizeDao.list(id);
            Preconditions.checkCondition(dto.getPrizes().stream().allMatch(prize -> existing.stream().anyMatch(old ->
                            old.getTier().equals(prize.getTier()) && old.getSlotCount().equals(prize.getSlotCount())
                                    && old.getAmount().compareTo(prize.getAmount()) == 0)),
                    messages.get("system.lottery.draw.closed"));
        }
        BeanUtils.copyProperties(dto, round);
        roundDao.updateById(round);
        savePrizes(id, dto);
    }

    @Transactional
    public void setActivityStatus(Long id, LotteryActivityStatus status) {
        scheduleLock.acquire();
        LotteryRoundBo round = requireRound(id);
        round.setActivityStatus(status);
        roundDao.updateById(round);
    }

    private LotteryRoundBo requireRound(Long id) {
        LotteryRoundBo round = id == null ? null : roundDao.selectById(id);
        Preconditions.checkCondition(round != null, messages.get("system.lottery.round.notFound"));
        return round;
    }

    private void requireNoOverlap(Long id, LotteryRoundDto dto) {
        Long count = roundDao.selectCount(new LambdaQueryWrapper<LotteryRoundBo>()
                .ne(id != null, LotteryRoundBo::getId, id)
                .lt(LotteryRoundBo::getStartTime, dto.getDrawTime())
                .gt(LotteryRoundBo::getDrawTime, dto.getStartTime()));
        Preconditions.checkCondition(count == 0, messages.get("system.lottery.time.overlap"));
    }

    private void validate(LotteryRoundDto dto) {
        Preconditions.checkArgument(dto != null && ClientBusinessStringRules.isCanonicalDisplayName(dto.getName(), 100),
                messages.get("system.lottery.name.invalid"));
        Preconditions.checkArgument(dto.getStartTime() != null && dto.getDrawTime() != null
                        && dto.getStartTime().isBefore(dto.getDrawTime()), messages.get("system.lottery.time.invalid"));
        Preconditions.checkArgument(dto.getVirtualEntryCount() != null && dto.getVirtualEntryCount() >= 0,
                messages.get("system.lottery.virtualCount.invalid"));
        Preconditions.checkArgument(dto.getPrizes() != null && dto.getPrizes().size() == PRIZE_TIER_COUNT,
                messages.get("system.lottery.prizes.invalid"));
        Set<Integer> tiers = new HashSet<>();
        for (LotteryPrizeDto prize : dto.getPrizes()) {
            Preconditions.checkArgument(prize != null && prize.getTier() != null
                            && prize.getTier() >= 1 && prize.getTier() <= PRIZE_TIER_COUNT && tiers.add(prize.getTier())
                            && prize.getSlotCount() != null && prize.getSlotCount() >= 1
                            && FinancialAmountRules.hasAtMostStorageScale(prize.getAmount())
                            && DecimalRules.hasAtMostTwoDecimalPlaces(prize.getAmount()) && prize.getAmount().signum() > 0,
                    messages.get("system.lottery.prizes.invalid"));
        }
    }

    private void savePrizes(Long id, LotteryRoundDto dto) {
        prizeDao.remove(id);
        dto.getPrizes().forEach(prize -> prizeDao.insert(id, prize));
    }

    private LotteryRoundVo toVo(LotteryRoundBo round) {
        LotteryRoundVo result = new LotteryRoundVo();
        BeanUtils.copyProperties(round, result);
        return result;
    }
}
