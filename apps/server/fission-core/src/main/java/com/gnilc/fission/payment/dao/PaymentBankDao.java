package com.gnilc.fission.payment.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankPageDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PaymentBankDao extends BaseMapper<PaymentBankBo> {
    IPage<PaymentBankBo> selectAdminPage(
            IPage<PaymentBankBo> page,
            @Param("query") PaymentBankPageDto query);
}
