package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.dto.PaymentTransactionPageDto;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionDataVo;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionVo;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;

import java.time.Instant;
import java.util.List;

/** 读取业务引用下的支付交易与尝试，并提供发起原文的独立审计入口。 */
public interface PaymentTransactionService
        extends IService<PaymentTransactionBo>, PaymentInitiationRecorder {
    /** 按确切交易号读取；lock 为 true 时使用 FOR UPDATE，调用方必须已有事务才能持有该行锁。 */
    PaymentTransactionBo getByTransactionNo(String transactionNo, boolean lock);

    /** 读取充值所属代收交易；无记录返回 null，多条记录属于数据契约错误，不能静默选一条。 */
    PaymentTransactionBo getUniqueCollection(Long depositId, boolean lock);

    List<PaymentTransactionBo> getCollectionsByDepositIds(List<Long> depositIds);

    /** 读取提现唯一的进行中尝试；重复活动尝试属于契约错误，lock 模式由调用方事务持有锁。 */
    PaymentTransactionBo getActiveTransfer(Long withdrawalId, boolean lock);

    /** 按创建时间、ID 倒序读取最近一次尝试；不能用于替换管理员命令明确给定的目标交易号。 */
    PaymentTransactionBo getLatestTransfer(Long withdrawalId, boolean lock);

    List<PaymentTransactionBo> getTransferHistory(Long withdrawalId);

    List<PaymentTransactionBo> getTransfersByWithdrawalIds(List<Long> withdrawalIds);

    List<PaymentTransactionBo> getStaleInProgressDeposits(Instant createdBefore);

    PageResult<PaymentTransactionVo> getPage(PaymentTransactionPageDto dto);

    PaymentTransactionDataVo getData(Long id);
}
