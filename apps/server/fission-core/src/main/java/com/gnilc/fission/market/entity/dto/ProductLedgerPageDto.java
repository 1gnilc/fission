package com.gnilc.fission.market.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.market.entity.enums.ProductLedgerType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProductLedgerPageDto extends PageParams {
    private Long productId;
    private Long orderId;
    private ProductLedgerType type;
}
