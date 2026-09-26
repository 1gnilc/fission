package com.gnilc.fission.lottery.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gnilc.fission.lottery.dao.LotteryNumberDao;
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
    private final LotteryNumberDao numberDao;

    public LotteryParticipationService(LotteryScheduleLock scheduleLock, LotteryRoundDao roundDao,
            LotteryNumberDao numberDao) {
        this.scheduleLock = scheduleLock;
        this.roundDao = roundDao;
        this.numberDao = numberDao;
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
                .ne(LotteryRoundBo::getProgressStatus, LotteryProgressStatus.SETTLED)
                .le(LotteryRoundBo::getStartTime, acceptedAt)
                .gt(LotteryRoundBo::getDrawTime, acceptedAt)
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
        numberDao.insert(number);
    }
}
