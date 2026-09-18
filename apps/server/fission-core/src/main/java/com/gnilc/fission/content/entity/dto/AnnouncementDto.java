package com.gnilc.fission.content.entity.dto;

import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import lombok.Data;

import java.util.List;

/** 公告受众与全部语言内容的保存输入。 */
@Data
public class AnnouncementDto {
    /** 必填公告受众范围；已启用公告不得切换范围。 */
    private AnnouncementScope scope;
    /** 指定客户公告需提供去重后 1 至 1000 个存在的客户主键，允许停用客户；全部客户范围忽略该列表并清空明确收件人。 */
    private List<Long> recipientIds;
    /** 已编写的各语言内容版本，英语版本必需，每种语言最多一项。 */
    private List<ContentVariantDto> variants;
}
