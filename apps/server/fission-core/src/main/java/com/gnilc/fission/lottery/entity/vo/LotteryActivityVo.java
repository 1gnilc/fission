package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;
import java.time.Instant;
import java.util.List;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;

@Data
public class LotteryActivityVo {
    private Long id;
    private String code;
    private Instant startTime;
    private Instant drawTime;
    private String timeZone;
    private LotteryProgressStatus progressStatus;
    private String entryCount;
    private List<LotteryPrizeVo> prizes;
}
