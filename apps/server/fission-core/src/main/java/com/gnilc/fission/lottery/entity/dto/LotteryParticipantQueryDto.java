package com.gnilc.fission.lottery.entity.dto;

import lombok.Data;
import com.gnilc.common.utils.PageParams;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class LotteryParticipantQueryDto extends PageParams {
    private String phone;
}
