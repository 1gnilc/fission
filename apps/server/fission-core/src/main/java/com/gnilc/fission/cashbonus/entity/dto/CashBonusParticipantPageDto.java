package com.gnilc.fission.cashbonus.entity.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.utils.ExactIntegerConverter;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.Instant;

@Data
@EqualsAndHashCode(callSuper = true)
public class CashBonusParticipantPageDto extends PageParams {
    private Long customerId;
    private String phone;
    private String status;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer progress;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer vipLevel;
    private String referralTier;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant joinedFrom;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant joinedTo;
}
