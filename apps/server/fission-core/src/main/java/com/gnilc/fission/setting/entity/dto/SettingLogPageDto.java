package com.gnilc.fission.setting.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.Instant;

/** 配置变更审计的分页筛选条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SettingLogPageDto extends PageParams {
    /** 可选的已注册配置名称，精确匹配。 */
    private String name;

    /** 可选的正数管理员主键，精确匹配。 */
    private Long adminId;

    /** 可选的 UTC 创建时间下界，包含该时刻。 */
    private Instant createTimeFrom;

    /** 可选的 UTC 创建时间上界，包含该时刻，不能早于下界。 */
    private Instant createTimeTo;
}
