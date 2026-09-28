package com.gnilc.fission.lottery.service;

import com.gnilc.fission.lottery.dao.LotteryNumberDao;
import com.gnilc.fission.lottery.entity.bo.LotteryNumberBo;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LotteryNumberService {
    private static final int MAX_ATTEMPTS = 10;
    private static final String NUMBER_UNIQUE_KEY = "uk_lottery_number_round_number";
    private final LotteryNumberDao numberDao;
    private final LotteryNumberGenerator numberGenerator;

    public LotteryNumberService(LotteryNumberDao numberDao, LotteryNumberGenerator numberGenerator) {
        this.numberDao = numberDao;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void create(LotteryNumberBo number) {
        int attempts = 0;
        while (true) {
            number.setId(null);
            number.setNumber(numberGenerator.generate());
            try {
                numberDao.insert(number);
                return;
            } catch (DuplicateKeyException exception) {
                // Only a number collision is retryable; first-deposit uniqueness must still fail.
                String message = exception.getMostSpecificCause().getMessage();
                if (++attempts >= MAX_ATTEMPTS || message == null || !message.contains(NUMBER_UNIQUE_KEY)) {
                    throw exception;
                }
            }
        }
    }
}
