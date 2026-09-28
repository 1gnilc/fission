package com.gnilc.fission.lottery.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.Instant;

@Data
@TableName("nv_lottery_number")
public class LotteryNumberBo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long roundId;
    private String number;
    private Long customerId;
    private Long sourceCustomerId;
    private Long sourcePaymentId;
    private Instant createTime;
    private String dialCode;
    private String phone;
}
