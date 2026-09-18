package com.gnilc.fission.content.entity.vo;

import lombok.Data;

/** 后台公告收件人的客户身份摘要。 */
@Data
public class AnnouncementRecipientVo {
    /** 收件人的客户主键，不是公告收件人关系主键。 */
    private Long id;
    /** 国家电话区号，不含加号；与本地手机号共同确定客户身份。 */
    private String dialCode;
    /** 本地手机号，与国家电话区号共同确定客户身份，保留原始表示。 */
    private String phone;
}
