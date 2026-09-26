package com.gnilc.fission.lottery.entity.dto;

import lombok.Data;
import com.gnilc.common.utils.PageParams;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class LotteryEntryPageDto extends PageParams {
    private Long roundId;
    private Boolean history;
}
