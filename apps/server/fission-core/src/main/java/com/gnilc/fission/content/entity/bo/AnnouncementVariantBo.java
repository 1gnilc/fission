package com.gnilc.fission.content.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
@TableName("nv_announcement_variant")
public class AnnouncementVariantBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long announcementId;
    private ContentLocale locale;
    private String title;
    private String body;
}
