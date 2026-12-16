package com.gnilc.fission.customer.entity.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.utils.ExactIntegerConverter;
import lombok.Data;
import java.time.Instant;
import lombok.EqualsAndHashCode;

/** Customer 后台分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerPageDto extends PageParams {
    /** 精确匹配的国家电话区号。 */
    private String dialCode;

    /** 精确匹配的本地手机号。 */
    private String phone;

    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer vipLevel;
    private Boolean everDeposited;
    private Instant activeTimeFrom;
    private Instant activeTimeTo;
    private Instant createTimeFrom;
    private Instant createTimeTo;

    /** 精确匹配的 Customer Account Status。 */
    private Boolean status;

    /** 精确匹配是否为参与运营统计的真实 Customer。 */
    private Boolean realCustomer;
}
