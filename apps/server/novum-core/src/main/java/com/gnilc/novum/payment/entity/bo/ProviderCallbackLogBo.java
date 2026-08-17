package com.gnilc.novum.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.novum.payment.entity.enums.ProviderCallbackLogResult;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

@Data
@TableName("nv_provider_callback_log")
public class ProviderCallbackLogBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    private Long paymentTransactionId;
    private String transactionNo;
    private String payload;
    private String contentType;
    private ProviderCallbackLogResult result;
    private String message;
    private String clientIp;
    private Integer httpStatus;
    private Boolean truncated;
}
