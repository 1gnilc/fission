package com.gnilc.fission.lottery.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gnilc.fission.lottery.dao.LotteryRoundDao;
import com.gnilc.fission.lottery.entity.bo.LotteryNumberBo;
import com.gnilc.fission.lottery.entity.bo.LotteryRoundBo;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class LotteryParticipationService {
    private final LotteryScheduleLock scheduleLock;
    private final LotteryRoundDao roundDao;
    private final LotteryNumberService lotteryNumbers;

    public LotteryParticipationService(LotteryScheduleLock scheduleLock, LotteryRoundDao roundDao,
            LotteryNumberService lotteryNumbers) {
        this.scheduleLock = scheduleLock;
        this.roundDao = roundDao;
        this.lotteryNumbers = lotteryNumbers;
    }

    /** All Collections acquire before balance locks, so draws cannot deadlock with Referral Rewards. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockPaymentApplication() {
        scheduleLock.acquireShared();
    }

    /** Consumes the first-payment fact supplied by the locked Deposit application. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordFirstDeposit(Long customerId, Long referrerId, Long paymentId, Instant acceptedAt) {
        if (referrerId == null) {
            return;
        }
        LotteryRoundBo round = roundDao.selectOne(new LambdaQueryWrapper<LotteryRoundBo>()
                .eq(LotteryRoundBo::getActivityStatus, LotteryActivityStatus.ENABLED)
                .eq(LotteryRoundBo::getProgressStatus, LotteryProgressStatus.IN_PROGRESS)
                .orderByAsc(LotteryRoundBo::getStartTime, LotteryRoundBo::getId)
                .last("LIMIT 1 FOR SHARE"));
        if (round == null) {
            return;
        }
        LotteryNumberBo number = new LotteryNumberBo();
        number.setRoundId(round.getId());
        number.setCustomerId(referrerId);
        number.setSourceCustomerId(customerId);
        number.setSourcePaymentId(paymentId);
        number.setCreateTime(acceptedAt);
        lotteryNumbers.create(number);
    }
}
