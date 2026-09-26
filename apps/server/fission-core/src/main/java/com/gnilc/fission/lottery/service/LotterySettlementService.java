package com.gnilc.fission.lottery.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.lottery.dao.LotteryPrizeDao;
import com.gnilc.fission.lottery.dao.LotteryRoundDao;
import com.gnilc.fission.lottery.dao.LotteryWinnerDao;
import com.gnilc.fission.lottery.entity.bo.LotteryRoundBo;
import com.gnilc.fission.lottery.entity.bo.LotteryWinnerBo;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import com.gnilc.fission.lottery.entity.vo.LotteryWinnerVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;

@Service
public class LotterySettlementService {
    private final LotteryRoundDao roundDao;
    private final LotteryPrizeDao prizeDao;
    private final LotteryWinnerDao winnerDao;
    private final LotteryScheduleLock scheduleLock;
    private final CustomerBalanceMovementService balanceMovements;
    private final Clock clock;
    private final I18nMessageService messages;

    public LotterySettlementService(LotteryRoundDao roundDao, LotteryPrizeDao prizeDao,
            LotteryWinnerDao winnerDao, LotteryScheduleLock scheduleLock,
            CustomerBalanceMovementService balanceMovements, Clock clock, I18nMessageService messages) {
        this.roundDao = roundDao;
        this.prizeDao = prizeDao;
        this.winnerDao = winnerDao;
        this.scheduleLock = scheduleLock;
        this.balanceMovements = balanceMovements;
        this.clock = clock;
        this.messages = messages;
    }

    @Transactional
    public void advance(Long id) {
        scheduleLock.acquire();
        LotteryRoundBo round = roundDao.selectById(id);
        if (round == null || round.getActivityStatus() == LotteryActivityStatus.DISABLED
                || round.getProgressStatus() == LotteryProgressStatus.SETTLED) {
            return;
        }
        Instant now = clock.instant();
        if (now.isBefore(round.getStartTime())) {
            return;
        }
        if (now.isBefore(round.getDrawTime())) {
            if (round.getProgressStatus() == LotteryProgressStatus.NOT_STARTED) {
                round.setProgressStatus(LotteryProgressStatus.IN_PROGRESS);
                roundDao.updateById(round);
            }
            return;
        }
        var prizes = prizeDao.list(id);
        var winners = winnerDao.list(id);
        Preconditions.checkCondition(prizes.size() == LotteryAdministrationService.PRIZE_TIER_COUNT
                        && prizes.stream().allMatch(prize -> winners.stream()
                        .filter(winner -> winner.getTier().equals(prize.getTier())).count() == prize.getSlotCount()),
                messages.get("system.lottery.winners.incomplete"));
        winners.sort(Comparator.comparing(LotteryWinnerVo::getCustomerId,
                Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(LotteryWinnerVo::getNumber));
        for (LotteryWinnerVo winner : winners) {
            LotteryWinnerBo settled = new LotteryWinnerBo();
            settled.setId(winner.getId());
            settled.setAmount(winner.getAmount());
            winnerDao.updateById(settled);
            if (winner.getCustomerId() != null) {
                balanceMovements.apply(winner.getCustomerId(), LedgerType.LOTTERY_REWARD,
                        winner.getAmount(), winner.getId().toString());
            }
        }
        round.setProgressStatus(LotteryProgressStatus.SETTLED);
        round.setSettledAt(now);
        roundDao.updateById(round);
    }
}
