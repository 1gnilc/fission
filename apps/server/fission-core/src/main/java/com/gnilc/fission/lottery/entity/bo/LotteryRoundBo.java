package com.gnilc.fission.lottery.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.lottery.entity.enums.LotteryActivityStatus;
import com.gnilc.fission.lottery.entity.enums.LotteryProgressStatus;
import lombok.Data;

import java.time.Instant;

@Data
@TableName("nv_lottery_round")
public class LotteryRoundBo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer del;
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    private String code;
    private Instant startTime;
    private Instant drawTime;
    private LotteryProgressStatus progressStatus;
    private LotteryActivityStatus activityStatus;
    private Long virtualEntryCount;
    private Instant settledAt;
}
