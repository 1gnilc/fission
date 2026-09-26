package com.gnilc.fission.lottery.entity.dto;

import lombok.Data;
import java.util.List;

@Data
public class LotteryWinnersDto {
    private List<LotteryWinnerDto> winners;
}
