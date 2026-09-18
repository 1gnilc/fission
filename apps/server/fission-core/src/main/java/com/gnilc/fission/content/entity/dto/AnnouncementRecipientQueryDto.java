package com.gnilc.fission.content.entity.dto;

import lombok.Data;

/** 后台选择公告收件人的电话身份搜索条件。 */
@Data
public class AnnouncementRecipientQueryDto {
    /** 必填的 1 至 3 位数字国家电话区号，不含加号，用于精确筛选。 */
    private String dialCode;
    /** 必填的本地手机号前缀，4 至 15 位数字，用于前缀匹配收件人。 */
    private String phonePrefix;
}
