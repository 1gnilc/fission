package com.gnilc.fission.customer.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerDescendantPageDto extends PageParams {
    private Long customerId;

}
