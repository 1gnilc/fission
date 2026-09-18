package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 管理员查看的提现详情，继承提现概览并提供全部代付尝试历史。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class WithdrawalDetailVo extends WithdrawalVo {
    /** 该提现的全部代付尝试，按创建时间、记录 ID 倒序；没有尝试时为空列表。 */
    private List<TransferAttemptVo> transferAttempts;
}
