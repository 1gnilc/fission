package com.gnilc.fission.content.entity.vo;

import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import lombok.Data;

import java.util.List;

/** 后台公告详情，包含全部语言内容与明确收件人。 */
@Data
public class AnnouncementInfoVo {
    /** 记录主键。 */
    private Long id;
    /** 是否启用；仅启用内容可进入客户侧可见内容集合。 */
    private Boolean enabled;
    /** 公告适用范围：全部客户或明确选定的客户集合。 */
    private AnnouncementScope scope;
    /** 已编写的各语言内容版本，英语版本必需，每种语言最多一项。 */
    private List<ContentVariantVo> variants;
    /** 指定公告当前的客户收件人列表；面向全部客户的公告为空列表。 */
    private List<AnnouncementRecipientVo> recipients;
}
