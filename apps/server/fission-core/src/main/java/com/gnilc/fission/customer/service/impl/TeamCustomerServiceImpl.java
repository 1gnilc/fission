package com.gnilc.fission.customer.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.dao.TeamCustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.bo.CustomerDirectRegistrationCount;
import com.gnilc.fission.customer.entity.bo.CustomerTeamCounts;
import com.gnilc.fission.customer.entity.bo.TeamCustomerBo;
import com.gnilc.fission.customer.entity.bo.TeamOverviewCounts;
import com.gnilc.fission.customer.entity.dto.CustomerTeamPageDto;
import com.gnilc.fission.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.fission.customer.entity.dto.TeamOverviewDto;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.CustomerTeamInfoVo;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.TeamCustomerService;
import com.gnilc.fission.referral.dao.ReferralTierDao;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.setting.service.ReferralLevelRates;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.utils.MaskUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gnilc.fission.customer.constant.TeamCustomerConstant.MAX_REFERRAL_LEVEL;

/** Team Customer 关系持久化与团队查询实现。 */
@Service
public class TeamCustomerServiceImpl extends ServiceImpl<TeamCustomerDao, TeamCustomerBo>
        implements TeamCustomerService {
    private final TeamCustomerDao teamCustomerDao;
    private final CustomerContextService customerContextService;
    private final ReferralTierDao referralTierDao;
    private final SettingService settingService;
    private final I18nMessageService i18nMessageService;
    private final Clock clock;

    /** 创建 Team Customer 服务实现。 */
    public TeamCustomerServiceImpl(
            TeamCustomerDao teamCustomerDao,
            CustomerContextService customerContextService,
            ReferralTierDao referralTierDao,
            SettingService settingService,
            I18nMessageService i18nMessageService,
            Clock clock) {
        this.teamCustomerDao = teamCustomerDao;
        this.customerContextService = customerContextService;
        this.referralTierDao = referralTierDao;
        this.settingService = settingService;
        this.i18nMessageService = i18nMessageService;
        this.clock = clock;
    }

    /** 将有序祖先映射为 L1-L3 Referral Relationships 并批量持久化。 */
    @Transactional
    @Override
    public void createRelationships(
            List<Long> ancestorCustomerIds,
            Long referredCustomerId) {
        if (ancestorCustomerIds == null) {
            throw registrationContractFailure(
                    "Referral ancestor list is missing");
        }
        if (ancestorCustomerIds.size() > MAX_REFERRAL_LEVEL) {
            throw registrationContractFailure(
                    "Referral ancestor list exceeds the supported depth");
        }
        if (referredCustomerId == null) {
            throw registrationContractFailure(
                    "Referred Customer ID is missing");
        }
        Set<Long> uniqueAncestorIds = new HashSet<>();
        List<TeamCustomerBo> relationships = new ArrayList<>(ancestorCustomerIds.size());
        for (int index = 0; index < ancestorCustomerIds.size(); index++) {
            Long ancestorCustomerId = ancestorCustomerIds.get(index);
            if (ancestorCustomerId == null) {
                throw referralContractFailure(
                        "Referral ancestor Customer ID is missing");
            }
            if (ancestorCustomerId.equals(referredCustomerId)) {
                throw referralContractFailure(
                        "Referral Relationship cannot use the referred Customer as an ancestor");
            }
            if (!uniqueAncestorIds.add(ancestorCustomerId)) {
                throw referralContractFailure(
                        "Referral ancestor Customer is duplicated");
            }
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
                    i18nMessageService.get("system.customer.registration.failed"));
        } catch (UnknownErrorException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.customer.registration.failed"), exception);
        }
    }

    /** 查询当前 Customer 的 Team Overview。 */
    @Override
    public TeamOverviewVo getTeamOverview(TeamOverviewDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.team.query.required"));
        Preconditions.checkArgument(dto.getTimezoneOffsetMinutes() != null
                        && dto.getTimezoneOffsetMinutes() >= -720
                        && dto.getTimezoneOffsetMinutes() <= 840,
                i18nMessageService.get("system.customer.team.timezone.invalid"));
        ZoneOffset offset = ZoneOffset.ofTotalSeconds(dto.getTimezoneOffsetMinutes() * 60);
        LocalDate localToday = clock.instant().atOffset(offset).toLocalDate();
        Instant todayStart = localToday.atStartOfDay().toInstant(offset);
        Instant tomorrowStart = localToday.plusDays(1).atStartOfDay().toInstant(offset);
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(
                customer.getId(), todayStart, tomorrowStart);
        TeamOverviewVo result = new TeamOverviewVo();
        result.setDirectRegistrationCount(counts.getDirectRegistrationCount());
        result.setQualifiedDirectReferralCount(counts.getQualifiedDirectReferralCount());
        result.setTotalTeamSize(counts.getTotalTeamSize());
        result.setLevel1Count(counts.getLevel1Count());
        result.setLevel2Count(counts.getLevel2Count());
        result.setLevel3Count(counts.getLevel3Count());
        result.setEverDepositedCustomerCount(counts.getEverDepositedCustomerCount());
        result.setTodayTeamSize(counts.getTodayTeamSize());
        result.setTodayNewEverDepositedCustomerCount(
                counts.getTodayNewEverDepositedCustomerCount());
        ReferralLevelRates levelRates = settingService.getReferralLevelRates();
        result.setLevel1CommissionRate(formatDecimal(levelRates.getLevel1()));
        result.setLevel2CommissionRate(formatDecimal(levelRates.getLevel2()));
        result.setLevel3CommissionRate(formatDecimal(levelRates.getLevel3()));
        result.setLevel1TotalEarned(zeroIfNull(counts.getLevel1TotalEarned()));
        result.setLevel2TotalEarned(zeroIfNull(counts.getLevel2TotalEarned()));
        result.setLevel3TotalEarned(zeroIfNull(counts.getLevel3TotalEarned()));
        result.setInvitationCode(customer.getInvitationCode());
        result.setReferralTier(customer.getReferralTier());
        result.setAutoTier(customer.getAutoTier());
        applyTierProgress(result, customer.getReferralTier(),
                counts.getQualifiedDirectReferralCount());
        return result;
    }

    /** 分页查询当前 Customer 指定层级的 Team Customers。 */
    @Override
    public PageResult<TeamCustomerVo> getTeamCustomerPage(TeamCustomerPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.team.query.required"));
        Preconditions.checkArgument(dto.getLevel() != null
                        && dto.getLevel() >= 1
                        && dto.getLevel() <= MAX_REFERRAL_LEVEL,
                i18nMessageService.get("system.customer.team.level.invalid"));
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

    /** 分页查询 Customer Administration 使用的完整 Team Customer 信息。 */
    @Override
    public PageResult<CustomerTeamVo> getCustomerTeamPage(CustomerTeamPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.team.query.required"));
        Preconditions.checkArgument(dto.getCustomerId() != null
                        && dto.getCustomerId() > 0,
                i18nMessageService.get(
                        "system.customer.team.customer.invalid"));
        Preconditions.checkArgument(dto.getLevel() != null
                        && dto.getLevel() >= 1
                        && dto.getLevel() <= MAX_REFERRAL_LEVEL,
                i18nMessageService.get("system.customer.team.level.invalid"));
        customerContextService.requireCustomer(dto.getCustomerId());
        IPage<CustomerTeamVo> page = teamCustomerDao.getCustomerTeamPage(
                dto.getPage(), dto.getCustomerId(), dto.getLevel());
        if (dto.getLevel() != 1) {
            page.getRecords().forEach(teamCustomer -> teamCustomer.setQualified(null));
        }
        return PageResult.of(page, page.getRecords());
    }

    /** 查询 Customer Administration 使用的 Team Info。 */
    @Override
    public CustomerTeamInfoVo getCustomerTeamInfo(Long customerId) {
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        CustomerTeamCounts counts = teamCustomerDao.getCustomerTeamCounts(customer.getId());
        CustomerTeamInfoVo result = new CustomerTeamInfoVo();
        result.setInvitationCode(customer.getInvitationCode());
        result.setReferralTier(customer.getReferralTier());
        result.setAutoTier(customer.getAutoTier());
        result.setQualifiedCount(customer.getQualifiedCount());
        result.setDirectRegistrationCount(counts.getLevel1TeamCount());
        result.setLevel1TeamCount(counts.getLevel1TeamCount());
        result.setLevel1EverDepositedCustomerCount(
                counts.getLevel1EverDepositedCustomerCount());
        result.setLevel2TeamCount(counts.getLevel2TeamCount());
        result.setLevel2EverDepositedCustomerCount(
                counts.getLevel2EverDepositedCustomerCount());
        result.setLevel3TeamCount(counts.getLevel3TeamCount());
        result.setLevel3EverDepositedCustomerCount(
                counts.getLevel3EverDepositedCustomerCount());
        return result;
    }

    /** 查询指定 Customer 某一层级的 Team Customer 数量。 */
    @Override
    public long getTeamCustomerCount(Long customerId, Integer level) {
        Preconditions.checkArgument(customerId != null && customerId > 0,
                i18nMessageService.get(
                        "system.customer.team.customer.invalid"));
        Preconditions.checkArgument(level != null
                        && level >= 1
                        && level <= MAX_REFERRAL_LEVEL,
                i18nMessageService.get("system.customer.team.level.invalid"));
        return lambdaQuery()
                .eq(TeamCustomerBo::getCustomerId, customerId)
                .eq(TeamCustomerBo::getLevel, level)
                .count();
    }

    /** 批量查询指定 Customers 的 L1 直接注册人数，未建立 L1 关系时返回零。 */
    @Override
    public Map<Long, Long> getDirectRegistrationCounts(List<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return Map.of();
        }
        List<Long> distinctCustomerIds = customerIds.stream().distinct().toList();
        Map<Long, Long> counts = new LinkedHashMap<>();
        distinctCustomerIds.forEach(customerId -> counts.put(customerId, 0L));
        for (CustomerDirectRegistrationCount count
                : teamCustomerDao.getDirectRegistrationCounts(distinctCustomerIds)) {
            counts.put(count.getCustomerId(), count.getDirectRegistrationCount());
        }
        return counts;
    }

    @Override
    public boolean qualifyDirect(Long customerId, Long teamCustomerId) {
        return teamCustomerDao.qualifyDirect(customerId, teamCustomerId) == 1;
    }

    private UnknownErrorException registrationContractFailure(
            String diagnostic) {
        return new UnknownErrorException(
                i18nMessageService.get("system.customer.registration.failed"),
                new IllegalStateException(diagnostic));
    }

    private IllegalConditionException referralContractFailure(
            String diagnostic) {
        return new IllegalConditionException(
                i18nMessageService.get("system.customer.referral.cycle"),
                new IllegalStateException(diagnostic));
    }

    private void applyTierProgress(
            TeamOverviewVo overview,
            String currentTier,
            Long qualifiedCount) {
        List<ReferralTierBo> managed = referralTierDao.selectManaged();
        Preconditions.checkError(managed != null && managed.size() == 3,
                i18nMessageService.get("system.referral.tier.configuration.invalid"));
        if ("REGULAR".equals(currentTier)) {
            overview.setCurrentTierRate("0.00");
            applyNextTier(overview, managed.get(0), qualifiedCount);
            return;
        }
        for (int index = 0; index < managed.size(); index++) {
            ReferralTierBo tier = managed.get(index);
            if (!tier.getTier().equals(currentTier)) {
                continue;
            }
            overview.setCurrentTierRate(tier.getRate().setScale(2).toPlainString());
            if (index == managed.size() - 1) {
                overview.setHighestTier(true);
            } else {
                applyNextTier(overview, managed.get(index + 1), qualifiedCount);
            }
            return;
        }
        throw new UnknownErrorException(
                i18nMessageService.get("system.referral.tier.configuration.invalid"));
    }

    private void applyNextTier(
            TeamOverviewVo overview,
            ReferralTierBo nextTier,
            Long qualifiedCount) {
        long count = qualifiedCount == null ? 0 : qualifiedCount;
        overview.setHighestTier(false);
        overview.setNextTier(nextTier.getTier());
        overview.setNextTierThreshold(nextTier.getThreshold());
        overview.setNextTierRemaining(Math.max(0, nextTier.getThreshold() - count));
    }

    private String formatDecimal(BigDecimal value) {
        return zeroIfNull(value).setScale(2).toPlainString();
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

}
