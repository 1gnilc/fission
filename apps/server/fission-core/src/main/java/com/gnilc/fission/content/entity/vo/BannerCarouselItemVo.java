package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

/** 客户侧已启用轮播的图片展示项。 */
@Data
public class BannerCarouselItemVo {
    /** 记录主键。 */
    private Long id;
    /** 内部用于派生图片地址的对象键，不序列化到 JSON。 */
    @JsonIgnore
    private String imageObjectKey;
    /** 由图片对象键派生的可访问地址。 */
    @ObjectKeyToUrl("imageObjectKey")
    private String imageUrl;
}
