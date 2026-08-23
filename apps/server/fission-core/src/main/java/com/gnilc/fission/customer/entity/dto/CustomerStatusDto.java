package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** Customer Account Status 变更输入。 */
@Data
public class CustomerStatusDto {
    /** 被管理 Customer 的主键。 */
    private Long customerId;

    /** 目标 Customer Account Status；{@code true} 表示 enabled，{@code false} 表示 disabled。 */
    private Boolean status;
}
