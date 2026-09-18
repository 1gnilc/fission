package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.util.List;

/** 按一个 Provider 批量导入银行名称和路由代码，按服务端银行合并标识合并。 */
@Data
public class PaymentBankImportDto {
    /** 必填的本批导入目标 Provider。 */
    private PaymentProvider provider;
    /** 一至一千行银行数据；同一合并标识与路由代码相同的重复行只计一次，冲突会拒绝整批。 */
    private List<PaymentBankImportRowDto> banks;
}
