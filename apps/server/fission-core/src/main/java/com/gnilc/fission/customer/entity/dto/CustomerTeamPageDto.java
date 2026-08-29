package com.gnilc.fission.customer.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Customer Administration 的 Team Customer 层级分页输入。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerTeamPageDto extends PageParams {
    /** 团队所属 Customer ID。 */
    private Long customerId;

    /** Team Customer 层级，取值为 1 至 3。 */
    private Integer level;
}
