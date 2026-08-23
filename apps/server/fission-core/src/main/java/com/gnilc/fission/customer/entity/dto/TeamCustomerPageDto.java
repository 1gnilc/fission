package com.gnilc.fission.customer.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Team Customer 层级分页输入。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TeamCustomerPageDto extends PageParams {
    /** Team Customer 层级，取值为 1 至 3。 */
    private Integer level;
}
