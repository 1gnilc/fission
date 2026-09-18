package com.gnilc.fission.payment.entity.vo;

import lombok.Data;

/** 一条回调日志的脱敏报文详情。 */
@Data
public class ProviderCallbackPayloadVo {
    /** 本次回调投递的独立日志 ID。 */
    private Long id;
    /** 已脱敏的回调报文快照，最多六十四 KiB；不应当用作原始验签输入。 */
    private String payload;
    /** 本次请求的 Content-Type 摘要，缺失时可为 {@code null}。 */
    private String contentType;
    /** 保存的回调报文是否因大小上限被截断。 */
    private Boolean truncated;
}
