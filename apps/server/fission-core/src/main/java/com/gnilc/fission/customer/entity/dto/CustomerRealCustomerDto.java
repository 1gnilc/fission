package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 修改 Customer 是否参与运营统计的输入。 */
@Data
public class CustomerRealCustomerDto {
    /** Customer ID。 */
    private Long customerId;

    /** 是否为参与运营统计的真实 Customer。 */
    private Boolean realCustomer;
}
