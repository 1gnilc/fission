package com.gnilc.novum.customer.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.customer.dao.TeamCustomerDao;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.entity.bo.TeamCustomerBo;
import com.gnilc.novum.customer.entity.bo.TeamOverviewCounts;
import com.gnilc.novum.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.novum.customer.entity.vo.TeamCustomerVo;
import com.gnilc.novum.customer.entity.vo.TeamOverviewVo;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.customer.service.TeamCustomerService;
import com.gnilc.novum.utils.MaskUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.gnilc.novum.customer.constant.TeamCustomerConstant.MAX_REFERRAL_LEVEL;

/** Team Customer 关系持久化与团队查询实现。 */
@Service
public class TeamCustomerServiceImpl extends ServiceImpl<TeamCustomerDao, TeamCustomerBo>
        implements TeamCustomerService {
    private final TeamCustomerDao teamCustomerDao;
    private final CustomerContextService customerContextService;
    private final I18nMessageService messages;

    /** 创建 Team Customer 服务实现。 */
    public TeamCustomerServiceImpl(
            TeamCustomerDao teamCustomerDao,
            CustomerContextService customerContextService,
            I18nMessageService messages) {
        this.teamCustomerDao = teamCustomerDao;
        this.customerContextService = customerContextService;
        this.messages = messages;
    }

    /** 将有序祖先映射为 L1-L3 Referral Relationships 并批量持久化。 */
    @Transactional
    @Override
    public void createRelationships(
            List<Long> ancestorCustomerIds,
            Long referredCustomerId) {
        Preconditions.checkError(ancestorCustomerIds != null
                        && ancestorCustomerIds.size() <= MAX_REFERRAL_LEVEL
                        && referredCustomerId != null,
                messages.get("system.customer.registration.failed"));
        Set<Long> uniqueAncestorIds = new HashSet<>();
        List<TeamCustomerBo> relationships = new ArrayList<>(ancestorCustomerIds.size());
        for (int index = 0; index < ancestorCustomerIds.size(); index++) {
            Long ancestorCustomerId = ancestorCustomerIds.get(index);
            Preconditions.checkCondition(ancestorCustomerId != null
                            && !ancestorCustomerId.equals(referredCustomerId)
                            && uniqueAncestorIds.add(ancestorCustomerId),
                    messages.get("system.customer.referral.cycle"));
            TeamCustomerBo relationship = new TeamCustomerBo();
            relationship.setCustomerId(ancestorCustomerId);
            relationship.setTeamCustomerId(referredCustomerId);
            relationship.setLevel(index + 1);
            relationships.add(relationship);
        }
        if (relationships.isEmpty()) {
            return;
        }
        try {
            Preconditions.checkError(saveBatch(relationships),
                    messages.get("system.customer.registration.failed"));
        } catch (UnknownErrorException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new UnknownErrorException(
                    messages.get("system.customer.registration.failed"), exception);
        }
    }

    /** 查询当前 Customer 的 Team Overview。 */
    @Override
    public TeamOverviewVo getTeamOverview() {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(customer.getId());
        TeamOverviewVo result = new TeamOverviewVo();
        result.setDirectRegistrationCount(counts.getDirectRegistrationCount());
        result.setQualifiedDirectReferralCount(counts.getQualifiedDirectReferralCount());
        result.setTotalTeamSize(counts.getTotalTeamSize());
        result.setLevel1Count(counts.getLevel1Count());
        result.setLevel2Count(counts.getLevel2Count());
        result.setLevel3Count(counts.getLevel3Count());
        result.setInvitationCode(customer.getInvitationCode());
        result.setReferralTier(customer.getReferralTier());
        result.setAutoTier(customer.getAutoTier());
        return result;
    }

    /** 分页查询当前 Customer 指定层级的 Team Customers。 */
    @Override
    public PageResult<TeamCustomerVo> getTeamCustomerPage(TeamCustomerPageDto dto) {
        Preconditions.checkArgument(dto != null
                        && dto.getLevel() != null
                        && dto.getLevel() >= 1
                        && dto.getLevel() <= MAX_REFERRAL_LEVEL,
                messages.get("system.customer.team.level.invalid"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<TeamCustomerVo> page = teamCustomerDao.getTeamCustomerPage(
                dto.getPage(), customer.getId(), dto.getLevel());
        for (TeamCustomerVo teamCustomer : page.getRecords()) {
            teamCustomer.setNickname(MaskUtils.maskNickname(teamCustomer.getNickname()));
            teamCustomer.setPhone(MaskUtils.maskPhone(
                    teamCustomer.getDialCode(), teamCustomer.getPhone()));
            teamCustomer.setDialCode(null);
            if (dto.getLevel() != 1) {
                teamCustomer.setQualified(null);
            }
        }
        return PageResult.of(page, page.getRecords());
    }

}
