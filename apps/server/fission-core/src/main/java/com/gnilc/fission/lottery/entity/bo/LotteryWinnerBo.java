package com.gnilc.fission.lottery.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;

@Data
@TableName("nv_lottery_winner")
public class LotteryWinnerBo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long roundId;
    private Integer tier;
    private Long numberId;
    private BigDecimal amount;
}
