package com.gnilc.fission.image.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import lombok.Getter;

/** 托管图片的上传生命周期状态。 */
@Getter
public enum ImageStatus {
    /** 已创建上传记录，等待对象上传及元数据确认。 */
    PENDING("PENDING"),
    /** 对象上传及元数据已确认，可被业务内容引用。 */
    READY("READY");

    /** 数据库持久化的固定图片状态编码。 */
    @EnumValue
    private final String value;

    ImageStatus(String value) {
        this.value = value;
    }

}
