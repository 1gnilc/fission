package com.gnilc.fission.lottery.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.PhoneIdentityRules;
import com.gnilc.fission.lottery.dao.LotteryNumberDao;
import com.gnilc.fission.lottery.dao.LotteryPrizeDao;
import com.gnilc.fission.lottery.dao.LotteryRoundDao;
import com.gnilc.fission.lottery.dao.LotteryWinnerDao;
import com.gnilc.fission.lottery.entity.bo.LotteryNumberBo;
import com.gnilc.fission.lottery.entity.bo.LotteryRoundBo;
import com.gnilc.fission.lottery.entity.bo.LotteryWinnerBo;
import com.gnilc.fission.lottery.entity.dto.LotteryWinnerDto;
import com.gnilc.fission.lottery.entity.dto.LotteryWinnersDto;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import com.gnilc.fission.lottery.entity.vo.LotteryPrizeVo;
import com.gnilc.fission.lottery.entity.vo.LotteryWinnerVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LotteryWinnerService {
    private final LotteryRoundDao roundDao;
    private final LotteryPrizeDao prizeDao;
    private final LotteryNumberDao numberDao;
    private final LotteryNumberService lotteryNumbers;
    private final LotteryWinnerDao winnerDao;
    private final LotteryScheduleLock scheduleLock;
    private final Clock clock;
    private final I18nMessageService messages;

    public LotteryWinnerService(LotteryRoundDao roundDao, LotteryPrizeDao prizeDao, LotteryNumberDao numberDao,
            LotteryWinnerDao winnerDao, LotteryScheduleLock scheduleLock, Clock clock, I18nMessageService messages,
            LotteryNumberService lotteryNumbers) {
        this.roundDao = roundDao;
        this.prizeDao = prizeDao;
        this.numberDao = numberDao;
        this.lotteryNumbers = lotteryNumbers;
        this.winnerDao = winnerDao;
        this.scheduleLock = scheduleLock;
        this.clock = clock;
        this.messages = messages;
    }

    @Transactional
    public void save(Long roundId, LotteryWinnersDto dto) {
        scheduleLock.acquire();
        LotteryRoundBo round = roundDao.selectById(roundId);
        Preconditions.checkCondition(round != null, messages.get("system.lottery.round.notFound"));
        Preconditions.checkCondition(round.getProgressStatus() != LotteryProgressStatus.SETTLED,
                messages.get("system.lottery.settled"));
        Preconditions.checkArgument(dto != null && dto.getWinners() != null,
                messages.get("system.lottery.winners.invalid"));
        Map<Integer, LotteryPrizeVo> prizes = prizeDao.list(roundId).stream()
                .collect(Collectors.toMap(LotteryPrizeVo::getTier, Function.identity()));
        Map<Long, LotteryWinnerVo> existing = winnerDao.list(roundId).stream()
                .collect(Collectors.toMap(LotteryWinnerVo::getId, Function.identity()));
        Map<Integer, Integer> counts = new HashMap<>();
        Set<Long> ids = new HashSet<>();
        Set<String> numbers = new HashSet<>();
        List<LotteryWinnerBo> next = new ArrayList<>();
        for (LotteryWinnerDto selection : dto.getWinners()) {
            Preconditions.checkArgument(selection != null && prizes.containsKey(selection.getTier()),
                    messages.get("system.lottery.winners.invalid"));
            Preconditions.checkArgument(selection.getId() == null
                            || (existing.containsKey(selection.getId()) && ids.add(selection.getId())),
                    messages.get("system.lottery.winners.invalid"));
            int count = counts.merge(selection.getTier(), 1, Integer::sum);
            Preconditions.checkArgument(count <= prizes.get(selection.getTier()).getSlotCount(),
                    messages.get("system.lottery.slots.exceeded"));
            LotteryNumberBo number = resolveNumber(roundId, selection, existing.get(selection.getId()));
            Preconditions.checkArgument(numbers.add(number.getNumber()), messages.get("system.lottery.number.duplicate"));
            LotteryWinnerBo winner = new LotteryWinnerBo();
            winner.setId(selection.getId());
            winner.setRoundId(roundId);
            winner.setTier(selection.getTier());
            winner.setNumberId(number.getId());
            next.add(winner);
        }
        winnerDao.delete(new LambdaQueryWrapper<LotteryWinnerBo>().eq(LotteryWinnerBo::getRoundId, roundId));
        next.forEach(winnerDao::insert);
        for (LotteryWinnerVo previous : existing.values()) {
            if (previous.getCustomerId() == null && !numbers.contains(previous.getNumber())) {
                numberDao.delete(new LambdaQueryWrapper<LotteryNumberBo>()
                        .eq(LotteryNumberBo::getRoundId, roundId)
                        .eq(LotteryNumberBo::getNumber, previous.getNumber())
                        .isNull(LotteryNumberBo::getCustomerId));
            }
        }
    }

    private LotteryNumberBo resolveNumber(Long roundId, LotteryWinnerDto selection, LotteryWinnerVo previous) {
        if (selection.getCustomerId() != null) {
            LotteryNumberBo number = findNumber(roundId, selection.getNumber());
            Preconditions.checkArgument(number != null && roundId.equals(number.getRoundId())
                            && selection.getCustomerId().equals(number.getCustomerId()),
                    messages.get("system.lottery.number.owner"));
            return number;
        }
        Preconditions.checkArgument(selection.getDialCode() != null
                        && PhoneIdentityRules.SUPPORTED_DIAL_CODES.contains(selection.getDialCode())
                        && PhoneIdentityRules.isNationalNumber(selection.getPhone()),
                messages.get("system.lottery.phone.invalid"));
        boolean reuse = previous != null && previous.getCustomerId() == null;
        Preconditions.checkArgument(selection.getNumber() == null
                        || (reuse && selection.getNumber().equals(previous.getNumber())),
                messages.get("system.lottery.number.owner"));
        LotteryNumberBo number = reuse ? findNumber(roundId, previous.getNumber()) : new LotteryNumberBo();
        number.setRoundId(roundId);
        number.setDialCode(selection.getDialCode());
        number.setPhone(selection.getPhone());
        if (reuse) {
            numberDao.updateById(number);
        } else {
            number.setCreateTime(clock.instant());
            lotteryNumbers.create(number);
        }
        return number;
    }

    private LotteryNumberBo findNumber(Long roundId, String number) {
        if (number == null) {
            return null;
        }
        return numberDao.selectOne(new LambdaQueryWrapper<LotteryNumberBo>()
                .eq(LotteryNumberBo::getRoundId, roundId)
                .eq(LotteryNumberBo::getNumber, number));
    }
}
