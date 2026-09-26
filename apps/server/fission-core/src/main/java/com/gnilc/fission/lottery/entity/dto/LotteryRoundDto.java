package com.gnilc.fission.lottery.entity.dto;

import lombok.Data;
import java.time.Instant;
import java.util.List;

@Data
public class LotteryRoundDto {
    private String name;
    private Instant startTime;
    private Instant drawTime;
    private Long virtualEntryCount;
    private List<LotteryPrizeDto> prizes;
}
