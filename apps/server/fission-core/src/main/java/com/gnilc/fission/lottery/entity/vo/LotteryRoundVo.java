package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;
import java.time.Instant;
import java.util.List;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;

@Data
public class LotteryRoundVo {
    private Long id;
    private String code;
    private Instant startTime;
    private Instant drawTime;
    private Instant settledAt;
    private LotteryProgressStatus progressStatus;
    private LotteryActivityStatus activityStatus;
    private Long virtualEntryCount;
    private List<LotteryPrizeVo> prizes;
    private List<LotteryWinnerVo> winners;
    private Long actualEntryCount;
}
