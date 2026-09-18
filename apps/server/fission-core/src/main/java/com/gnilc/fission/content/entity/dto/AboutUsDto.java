package com.gnilc.fission.content.entity.dto;

import lombok.Data;

import java.util.List;

/** 关于我们单例内容所有语言正文的替换输入。 */
@Data
public class AboutUsDto {
    /** 已编写的各语言内容版本，英语版本必需，每种语言最多一项。 */
    private List<AboutUsVariantDto> variants;
}
