package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.time.Instant;

/** 后台轮播图片管理详情。 */
@Data
public class BannerVo {
    /** 记录主键。 */
    private Long id;
    /** 记录创建时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant updateTime;
    /** 托管图片的稳定对象键，业务记录不存储展示 URL。 */
    private String imageObjectKey;
    /** 由图片对象键派生的可访问地址。 */
    @ObjectKeyToUrl("imageObjectKey")
    private String imageUrl;
    /** 轮播展示顺序，数值越小越靠前，同值按主键排序。 */
    private Integer sort;
    /** 是否启用；仅启用内容可进入客户侧可见内容集合。 */
    private Boolean enabled;
}
