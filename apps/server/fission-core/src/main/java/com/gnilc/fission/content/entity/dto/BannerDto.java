package com.gnilc.fission.content.entity.dto;

import lombok.Data;

/** 后台轮播图片及顺序的保存输入。 */
@Data
public class BannerDto {
    /** 必填且已经完成上传的托管图片对象键。 */
    private String imageObjectKey;
    /** 必填非负展示顺序，数值越小越靠前，同值按主键排序。 */
    private Integer sort;
}
