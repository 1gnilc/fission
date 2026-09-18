package com.gnilc.fission.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.market.entity.bo.ProductOrderBo;
import com.gnilc.fission.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.fission.market.entity.dto.ProductLedgerPageDto;
import com.gnilc.fission.market.entity.dto.ProductOrderPageDto;
import com.gnilc.fission.market.entity.dto.ProductPurchaseDto;
import com.gnilc.fission.market.entity.dto.ProductTransferOutDto;
import com.gnilc.fission.market.entity.vo.ProductCustomerSummaryVo;
import com.gnilc.fission.market.entity.vo.ProductLedgerVo;
import com.gnilc.fission.market.entity.vo.ProductOrderVo;
import com.gnilc.fission.market.entity.vo.WorkConfigVo;

import java.util.List;

/** 客户收益产品的购买、按工作日领取收益和收益转入可用余额入口。 */
public interface ProductOrderService extends IService<ProductOrderBo> {
    /**
     * 校验当前客户、支付密码和产品可售状态，购买当前无有效订单的产品。
     * 订单、本金扣款、产品流水及永久购买资格在同一事务提交；到期时间采用当前工作日历。
     */
    ProductOrderVo purchase(ProductPurchaseDto dto);
    /**
     * 为当前客户的有效订单领取配置工作日的收益；同一或更早工作日期不能再次领取。
     * 收益按订单本金和当前适用日利率计算，HALF_UP 到两位且至少为 0.01 NGN，暂存订单收益余额。
     */
    ProductOrderVo completeWork(ProductCompleteWorkDto dto);
    /** 校验归属和支付密码，将正数订单收益原子转入客户可用余额；订单到期不阻止转出已有收益。 */
    void transferOut(ProductTransferOutDto dto);
    /** 分页查询当前客户的订单；展示状态按查询时刻计算，不写回订单。 */
    PageResult<ProductOrderVo> pageOrders(ProductOrderPageDto dto);
    /** 分页查询当前客户的产品流水，不能通过筛选条件查询其他客户的记录。 */
    PageResult<ProductLedgerVo> pageLedgers(ProductLedgerPageDto dto);
    /** 按产品汇总当前客户的订单和收益，工作完成情况以当前配置时区的日历日判定。 */
    List<ProductCustomerSummaryVo> getProductSummaries();
    /** 返回当前工作日历允许的星期及当前时刻是否允许工作，不以客户端日期代替服务端判断。 */
    WorkConfigVo getWorkConfig();
}
