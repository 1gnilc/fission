package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
public class LotteryPublishedVo {
    private Long id;
    private String name;
    private Instant drawTime;
    private List<LotteryPublicWinnerVo> winners;
}
