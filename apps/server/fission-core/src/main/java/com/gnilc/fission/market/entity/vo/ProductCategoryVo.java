package com.gnilc.fission.market.entity.vo;

import lombok.Data;

import java.time.Instant;

@Data
public class ProductCategoryVo {
    private Long id;
    private String name;
    private String code;
    private Instant createTime;
    private Instant updateTime;
}
