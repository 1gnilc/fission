package com.gnilc.fission.content.entity.dto;

import lombok.Data;

/** 管理员替换新闻浏览量的输入。 */
@Data
public class NewsViewCountDto {
    /** 必填且非负的目标浏览次数，替换当前值。 */
    private Long viewCount;
}
