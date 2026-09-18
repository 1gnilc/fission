package com.gnilc.fission.market.entity.dto;

import lombok.Data;

/** 收益产品分类创建或更新输入。 */
@Data
public class ProductCategoryDto {
    /** 更新时必填的分类主键，创建时不使用。 */
    private Long id;
    /** 必填分类名称，至多 100 个字符，首尾不得为空白且不含控制字符。 */
    private String name;
    /** 必填唯一业务编码，以英文字母开头，后续仅字母、数字或下划线，总长至多 64；被产品引用后不可修改。 */
    private String code;
}
