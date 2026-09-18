package com.gnilc.fission.market.entity.vo;

import lombok.Data;

import java.time.Instant;

/** 收益产品分类的展示信息。 */
@Data
public class ProductCategoryVo {
    /** 记录主键。 */
    private Long id;
    /** 产品分类展示名称。 */
    private String name;
    /** 产品分类唯一业务编码；分类被任意产品引用后不可修改。 */
    private String code;
    /** 记录创建时间，使用 UTC 时间点。 */
    private Instant createTime;
    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    private Instant updateTime;
}
