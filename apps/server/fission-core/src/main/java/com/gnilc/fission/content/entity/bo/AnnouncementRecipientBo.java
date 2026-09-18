package com.gnilc.fission.content.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 定向公告与一个明确客户收件人的归属关系。 */
@Data
@TableName("nv_announcement_recipient")
public class AnnouncementRecipientBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 所属公告主键。 */
    private Long announcementId;
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;
}
