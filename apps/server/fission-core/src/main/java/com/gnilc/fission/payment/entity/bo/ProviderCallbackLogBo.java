package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 一次 Provider 回调投递的独立审计记录，重复投递也保留日志。 */
@Data
@TableName("nv_provider_callback_log")
public class ProviderCallbackLogBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 本次回调投递的独立日志 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 完成本次回调处理并准备记录日志的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 路由绑定的支付交易记录 ID。 */
    private Long paymentTransactionId;
    /** 本次回调关联的权威支付子交易 ID；未产生或未匹配子交易时为 {@code null}。 */
    private Long paymentSubTransactionId;
    /** 路由绑定的平台支付交易号。 */
    private String transactionNo;
    /** 已脱敏的回调报文快照，最多六十四 KiB；不应当用作原始验签输入。 */
    private String payload;
    /** 本次请求的 Content-Type 摘要，缺失时可为 {@code null}。 */
    private String contentType;
    /** 回调处理分类，独立于支付业务结果和 Provider ACK。 */
    private ProviderCallbackLogResult result;
    /** 稳定、脱敏的处理诊断，不等同于 Provider 确认正文。 */
    private String message;
    /** 保存日志时计划回复的 ACK HTTP 状态，不保证响应已写出或被 Provider 接收。 */
    private Integer httpStatus;
    /** 保存的回调报文是否因大小上限被截断。 */
    private Boolean truncated;
}
