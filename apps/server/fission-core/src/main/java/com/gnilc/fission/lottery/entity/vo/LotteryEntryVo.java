package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;
import java.time.Instant;
import java.math.BigDecimal;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;

@Data
public class LotteryEntryVo {
    private String number;
    private Long roundId;
    private String roundCode;
    private Instant drawTime;
    private String timeZone;
    private Instant createTime;
    private LotteryProgressStatus progressStatus;
    private Integer tier;
    @FormatBigDecimal
    private BigDecimal amount;
}
