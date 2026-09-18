package com.gnilc.fission.setting.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 当前注册赠金与正常地区配置。 */
@Data
public class RegSettingVo {
    /** 成功注册时一次性赠送的余额金额，单位为 NGN、最多两位小数，非负。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal regGiftAmount;

    /** 正常注册或活跃地区的两位代码集合，持久化时转大写、去重并排序；空集合表示关闭地区异常提示，不限制注册。 */
    private List<String> normalRegistrationCountryCodes = List.of();
}
