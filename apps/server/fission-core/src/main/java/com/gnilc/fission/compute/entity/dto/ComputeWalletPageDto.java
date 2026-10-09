package com.gnilc.fission.compute.entity.dto;
import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.compute.entity.enums.ComputeWalletRecordType;
import lombok.Data;
import lombok.EqualsAndHashCode;
@Data
@EqualsAndHashCode(callSuper = true)
public class ComputeWalletPageDto extends PageParams {
    private ComputeWalletRecordType type;
}
