package com.gnilc.fission.setting.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.Instant;

/** Setting Log 分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SettingLogPageDto extends PageParams {
    /** 精确匹配的 Setting 名称。 */
    private String name;

    /** 精确匹配的 Admin ID。 */
    private Long adminId;

    /** UTC 创建时间范围的包含下界。 */
    private Instant createTimeFrom;

    /** UTC 创建时间范围的排除上界。 */
    private Instant createTimeTo;
}
