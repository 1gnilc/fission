package com.gnilc.fission.customer.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.exception.AuthenticationFailedException;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnauthorizedException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.dto.CustomerBalanceAdjustmentDto;
import com.gnilc.fission.customer.entity.dto.CustomerDailyEarningRateDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginPasswordReplacementDto;
import com.gnilc.fission.customer.entity.dto.CustomerPageDto;
import com.gnilc.fission.customer.entity.dto.CustomerProfileDto;
import com.gnilc.fission.customer.entity.dto.CustomerRegistrationDto;
import com.gnilc.fission.customer.entity.dto.CustomerRealCustomerDto;
import com.gnilc.fission.customer.entity.dto.CustomerStatusDto;
import com.gnilc.fission.customer.entity.vo.CustomerDetailVo;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerSummaryVo;
import com.gnilc.fission.customer.entity.vo.CustomerTokenVo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Customer 应用服务。
 */
public interface CustomerService extends IService<CustomerBo> {

    /**
     * 注册受邀请的 Customer，并原子创建访问身份和团队关系。
     *
     * @param dto Customer 注册输入
     * @throws InvalidArgumentException 输入格式无效或邀请码不存在
     * @throws IllegalConditionException Phone Identity 已存在、邀请人不可用或邀请链成环
     * @throws UnknownErrorException 注册数据未能完整持久化
     */
    void register(CustomerRegistrationDto dto);

    /**
     * 校验 Customer 凭据并建立 Session。
     *
     * @param dto Customer 登录凭据
     * @return 新建的 Customer Token Pair
     * @throws AuthenticationFailedException Phone Identity 或密码错误
     * @throws IllegalConditionException Customer 已被禁用
     */
    CustomerTokenVo login(CustomerLoginDto dto);

    /**
     * 使用 Refresh Token 轮换 Access Token。
     *
     * @param refreshToken Customer Refresh Token
     * @return 更新后的 Customer Token Pair
     * @throws UnauthorizedException Refresh Token 缺失、无效或已过期
     */
    CustomerTokenVo refresh(String refreshToken);

    /**
     * 注销 Refresh Token 对应的 Customer Session。
     *
     * @param refreshToken Customer Refresh Token
     * @throws UnauthorizedException Refresh Token 缺失或未对应有效 Session
     */
    void logout(String refreshToken);

    /**
     * 获取当前已认证 Customer 的公开资料。
     *
     * @return 当前 Customer 资料
     */
    CustomerInfoVo getUserInfo();

    /** 更新当前 Customer Profile。 */
    void updateProfile(CustomerProfileDto dto);

    /** 修改当前 Customer 登录密码并保留现有 Session。 */
    void changePassword(CustomerLoginPasswordChangeDto dto);

    /** 分页查询 Customer 信息。 */
    PageResult<CustomerSummaryVo> getCustomerPage(CustomerPageDto dto);

    /** 查询指定 Customer 信息。 */
    CustomerDetailVo getCustomerInfo(Long customerId);

    /** 替换指定 Customer 登录密码并保留现有 Session。 */
    void replacePassword(CustomerLoginPasswordReplacementDto dto);

    /** 更新客户启用状态；禁用提交后清理现有会话，保留历史记录及被动资金处理能力。 */
    void updateStatus(CustomerStatusDto dto);

    /** 修改当前真实客户分类，影响历史运营统计贡献，不改客户启用状态或历史业务事实。 */
    void updateRealCustomer(CustomerRealCustomerDto dto);

    /** 设置或清空指定 Customer 的 Daily Earning Rate Override。 */
    void updateDailyEarningRateOverride(CustomerDailyEarningRateDto dto);

    /** 以 Company Reward 增加指定 Customer 的可用余额。 */
    void addBalance(CustomerBalanceAdjustmentDto dto);

    /** 以 Penalty 扣减指定 Customer 的可用余额。 */
    void deductBalance(CustomerBalanceAdjustmentDto dto);

    /** 在调用方已有事务内累加充值入账金额，不改变可用余额；是否重复入账由充值工作流控制。 */
    boolean increaseDepositTotal(Long customerId, BigDecimal paidAmount);

    /** 仅将尚未标记的已充值事实从 false 改为 true；返回本次是否改变，触发资格由所属结算流程判断。 */
    boolean markEverDeposited(Long customerId);

    /** 永久标记 Customer 已成功购买过 Earning Product。 */
    void markEverPurchasedProduct(Long customerId);

    /** 原子增加有效直接推荐人数；调用方必须先取得首次直接资格，重复调用不会自动去重。 */
    boolean incrementQualifiedCount(Long customerId);

    /** 仅在客户仍启用自动晋级且当前档位匹配时更新为下一档；返回条件更新是否成功。 */
    boolean updateAutomaticTier(Long customerId, String currentTier, String nextTier);

    /** 按已持久化的团队层级返回推荐祖先，供同一笔结算分配层级奖励。 */
    List<CustomerBo> getReferralAncestors(Long teamCustomerId);

    /** 累加成功提现的申请金额；与最终提现状态同事务处理，一次性责任属于提现工作流。 */
    boolean increaseWithdrawTotal(Long customerId, BigDecimal amount);

    /**
     * 按国家电话区号和手机号查询 Customer。
     *
     * @param dialCode 国家电话区号
     * @param phone 手机号
     * @return Customer；不存在时返回 {@code null}
     */
    CustomerBo getCustomerByPhone(String dialCode, String phone);

    /**
     * 按邀请码查询 Customer。
     *
     * @param invitationCode 邀请码
     * @return Customer；不存在时返回 {@code null}
     */
    CustomerBo getCustomerByInvitationCode(String invitationCode);

    /**
     * 按 RBAC User ID 查询 Customer。
     *
     * @param userId RBAC User ID
     * @return Customer；不存在时返回 {@code null}
     */
    CustomerBo getCustomerByUserId(Long userId);

    /**
     * 按 Customer ID 查询 Customer。
     *
     * @param customerId Customer ID
     * @return Customer；不存在时返回 {@code null}
     */
    CustomerBo getCustomer(Long customerId);

    /**
     * 按 Customer ID 查询 Customer，并按需锁定记录。
     *
     * @param customerId Customer ID
     * @param lock 是否添加 {@code FOR UPDATE}
     *             为 true 时调用方须保持事务，锁只持续到事务结束
     * @return Customer；不存在时返回 {@code null}
     */
    CustomerBo getCustomer(Long customerId, boolean lock);

}
