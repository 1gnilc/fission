package com.gnilc.fission.lottery.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gnilc.fission.lottery.dao.LotteryRoundDao;
import com.gnilc.fission.lottery.entity.bo.LotteryRoundBo;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
public class LotteryScheduler {
    private static final Logger log = LoggerFactory.getLogger(LotteryScheduler.class);
    private final LotteryRoundDao roundDao;
    private final LotterySettlementService settlement;
    private final Clock clock;

    public LotteryScheduler(LotteryRoundDao roundDao, LotterySettlementService settlement, Clock clock) {
        this.roundDao = roundDao;
        this.settlement = settlement;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT10S", initialDelayString = "PT10S")
    public void advance() {
        Instant now = clock.instant();
        var due = roundDao.selectList(new LambdaQueryWrapper<LotteryRoundBo>()
                .eq(LotteryRoundBo::getActivityStatus, LotteryActivityStatus.ENABLED)
                .ne(LotteryRoundBo::getProgressStatus, LotteryProgressStatus.SETTLED)
                .and(query -> query.eq(LotteryRoundBo::getProgressStatus, LotteryProgressStatus.NOT_STARTED)
                        .le(LotteryRoundBo::getStartTime, now).or().le(LotteryRoundBo::getDrawTime, now))
                .orderByAsc(LotteryRoundBo::getDrawTime, LotteryRoundBo::getId));
        for (LotteryRoundBo round : due) {
            try {
                settlement.advance(round.getId());
            } catch (RuntimeException exception) {
                log.error("Lottery round {} could not advance", round.getId(), exception);
            }
        }
    }
}
