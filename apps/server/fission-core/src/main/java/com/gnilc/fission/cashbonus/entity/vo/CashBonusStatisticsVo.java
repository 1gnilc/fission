package com.gnilc.fission.cashbonus.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CashBonusStatisticsVo {
    private int participantCount;
    private int todayParticipantCount;
    private int readyCount;
    private int paidCount;
    @FormatBigDecimal
    private BigDecimal totalPaidAmount;
    @FormatBigDecimal
    private BigDecimal todayPaidAmount;
}
