package com.gnilc.fission.finance.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

/** 管理员查询客户余额流水的分页条件；同时指定方向和类型时必须一致。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerLedgerQueryDto extends PageParams {
    /** 客户国家电话区号精确筛选；与本地号码同时提供或同时省略。 */
    private String dialCode;
    /** 客户本地号码精确筛选；与国家电话区号同时提供或同时省略。 */
    private String phone;
    /** 可选的余额变动方向筛选。 */
    private LedgerDirection direction;
    /** 可选的余额变动业务类型筛选。 */
    private LedgerType type;
    /** 业务记录引用精确筛选；为 {@code null} 或空字符串时不限制。 */
    private String ref;
    /** 变动金额下限，单位 NGN，非负且最多两位有效小数，包含边界。 */
    private BigDecimal amountMin;
    /** 变动金额上限，单位 NGN，非负且最多两位有效小数，包含边界且不得小于下限。 */
    private BigDecimal amountMax;
    /** 流水创建时间下限，UTC 时间点，包含边界。 */
    private Instant createdFrom;
    /** 流水创建时间上限，UTC 时间点，包含边界且不得早于下限。 */
    private Instant createdTo;
}
