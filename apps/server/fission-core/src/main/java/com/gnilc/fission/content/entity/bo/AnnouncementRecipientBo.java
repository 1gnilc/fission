package com.gnilc.fission.content.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** Explicit Customer membership of a Targeted Announcement. */
@Data
@TableName("nv_announcement_recipient")
public class AnnouncementRecipientBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long announcementId;
    private Long customerId;
}
