package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

/** Public Banner Carousel item. */
@Data
public class BannerCarouselItemVo {
    private Long id;
    @JsonIgnore
    private String imageObjectKey;
    @ObjectKeyToUrl("imageObjectKey")
    private String imageUrl;
}
