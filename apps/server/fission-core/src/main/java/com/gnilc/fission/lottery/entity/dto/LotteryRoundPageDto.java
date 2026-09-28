package com.gnilc.fission.lottery.entity.dto;

import lombok.Data;
import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class LotteryRoundPageDto extends PageParams {
    private String code;
    private LotteryProgressStatus progressStatus;
    private LotteryActivityStatus activityStatus;
}
