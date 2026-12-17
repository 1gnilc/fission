package com.gnilc.fission.cashbonus.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.cashbonus.dao.CashBonusDao;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusFriendPageDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusParticipantPageDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusRewardPageDto;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusSettingsDto;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusAdminFriendVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusEstimateVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusParticipantVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusRewardVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusSettingsVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusStatisticsVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class CashBonusAdministrationService {
    private final CashBonusDao bonuses;
    private final CashBonusSettingsService settings;
    private final I18nMessageService messages;
    private final Clock clock;

    public CashBonusEstimateVo estimate(CashBonusSettingsDto draft) {
        CashBonusSettingsVo rules = settings.validate(draft);
        int count = bonuses.countEligible(rules);
        return new CashBonusEstimateVo(count, rules.getRewardAmount().multiply(BigDecimal.valueOf(count)));
    }

    public CashBonusStatisticsVo statistics(String timezone) {
        String invalid = messages.get("system.statistics.timezone.invalid");
        Preconditions.checkArgument(timezone != null && !timezone.isBlank(), invalid);
        ZoneId zone;
        try {
            zone = ZoneId.of(timezone);
        } catch (DateTimeException error) {
            throw new InvalidArgumentException(invalid, error);
        }
        LocalDate today = clock.instant().atZone(zone).toLocalDate();
        return bonuses.statistics(settings.current(), today.atStartOfDay(zone).toInstant(),
                today.plusDays(1).atStartOfDay(zone).toInstant());
    }

    public PageResult<CashBonusParticipantVo> participants(CashBonusParticipantPageDto query) {
        checkRange(query.getJoinedFrom(), query.getJoinedTo());
        IPage<CashBonusParticipantVo> requested = query.getPage();
        // Preserve the computed status and progress in the count query, including all bound parameters.
        Page<CashBonusParticipantVo> page = new Page<>(requested.getCurrent(), requested.getSize());
        page.setOptimizeCountSql(false);
        return PageResult.of(bonuses.participants(page, query, settings.current()));
    }

    public CashBonusParticipantVo detail(Long id) {
        CashBonusParticipantVo entry = bonuses.participant(id, settings.current());
        Preconditions.checkCondition(entry != null, messages.get("system.cashBonus.participant.missing"));
        return entry;
    }

    public PageResult<CashBonusAdminFriendVo> friends(CashBonusFriendPageDto query) {
        Preconditions.checkArgument(query.getCustomerId() != null && query.getCustomerId() > 0,
                messages.get("system.customer.selection.required"));
        CashBonusSettingsVo rules = settings.current();
        Preconditions.checkCondition(bonuses.participant(query.getCustomerId(), rules) != null,
                messages.get("system.cashBonus.participant.missing"));
        return PageResult.of(bonuses.friends(query.getPage(), query.getCustomerId(), rules, false));
    }

    public PageResult<CashBonusRewardVo> rewards(CashBonusRewardPageDto query) {
        checkRange(query.getPaidFrom(), query.getPaidTo());
        BigDecimal min = query.getMinAmount();
        BigDecimal max = query.getMaxAmount();
        Preconditions.checkArgument((min == null || min.signum() >= 0)
                        && (max == null || max.signum() >= 0)
                        && (min == null || max == null || min.compareTo(max) <= 0),
                messages.get("system.ledger.amount.range.invalid"));
        return PageResult.of(bonuses.rewards(query.getPage(), query));
    }

    private void checkRange(Instant from, Instant to) {
        Preconditions.checkArgument(from == null || to == null || !from.isAfter(to),
                messages.get("system.statistics.range.invalid"));
    }
}
