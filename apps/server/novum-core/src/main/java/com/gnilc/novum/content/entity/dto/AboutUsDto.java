package com.gnilc.novum.content.entity.dto;

import lombok.Data;

import java.util.List;

@Data
public class AboutUsDto {
    private List<AboutUsVariantDto> variants;
}
