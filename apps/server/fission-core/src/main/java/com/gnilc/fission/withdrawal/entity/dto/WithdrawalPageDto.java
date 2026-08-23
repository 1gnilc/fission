package com.gnilc.fission.withdrawal.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Set;

@Data
@EqualsAndHashCode(callSuper = true)
public class WithdrawalPageDto extends PageParams {
    private Set<WithdrawalStatus> statuses;
}
