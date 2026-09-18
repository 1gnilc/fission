package com.gnilc.fission.content.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.content.dao.AnnouncementDao;
import com.gnilc.fission.content.dao.AnnouncementRecipientDao;
import com.gnilc.fission.content.dao.AnnouncementVariantDao;
import com.gnilc.fission.content.entity.bo.AnnouncementBo;
import com.gnilc.fission.content.entity.bo.AnnouncementRecipientBo;
import com.gnilc.fission.content.entity.bo.AnnouncementVariantBo;
import com.gnilc.fission.content.entity.dto.AnnouncementDto;
import com.gnilc.fission.content.entity.dto.AnnouncementRecipientQueryDto;
import com.gnilc.fission.content.entity.dto.ContentVariantDto;
import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import com.gnilc.fission.content.entity.vo.AnnouncementDetailVo;
import com.gnilc.fission.content.entity.vo.AnnouncementInfoVo;
import com.gnilc.fission.content.entity.vo.AnnouncementRecipientVo;
import com.gnilc.fission.content.entity.vo.AnnouncementVo;
import com.gnilc.fission.content.entity.vo.ContentVariantVo;
import com.gnilc.fission.content.service.AnnouncementService;
import com.gnilc.fission.content.support.ContentBodyHtmlProcessor;
import com.gnilc.fission.content.support.ContentLocaleResolver;
import com.gnilc.fission.content.support.ContentVariantValidator;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 管理公告受众、发布状态和从属内容，按当前访问身份返回全部适用公告。 */
@Service
public class AnnouncementServiceImpl extends ServiceImpl<AnnouncementDao, AnnouncementBo>
        implements AnnouncementService {
    private static final int MAX_RECIPIENTS = 1_000;
    private static final int RECIPIENT_SEARCH_LIMIT = 20;

    private final AnnouncementVariantDao announcementVariantDao;
    private final AnnouncementRecipientDao announcementRecipientDao;
    private final CustomerService customerService;
    private final CustomerContextService customerContextService;
    private final ContentVariantValidator variantValidator;
    private final ContentLocaleResolver localeResolver;
    private final ContentBodyHtmlProcessor bodyHtmlProcessor;
    private final I18nMessageService i18nMessageService;

    public AnnouncementServiceImpl(
            AnnouncementVariantDao announcementVariantDao,
            AnnouncementRecipientDao announcementRecipientDao,
            CustomerService customerService,
            CustomerContextService customerContextService,
            ContentVariantValidator variantValidator,
            ContentLocaleResolver localeResolver,
            ContentBodyHtmlProcessor bodyHtmlProcessor,
            I18nMessageService i18nMessageService) {
        this.announcementVariantDao = announcementVariantDao;
        this.announcementRecipientDao = announcementRecipientDao;
        this.customerService = customerService;
        this.customerContextService = customerContextService;
        this.variantValidator = variantValidator;
        this.localeResolver = localeResolver;
        this.bodyHtmlProcessor = bodyHtmlProcessor;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public PageResult<AnnouncementVo> getAnnouncementPage(PageParams params) {
        PageParams query = params == null ? new PageParams() : params;
        IPage<AnnouncementBo> page = lambdaQuery()
                .orderByAsc(AnnouncementBo::getId)
                .page(query.getPage());
        List<Long> announcementIds = page.getRecords().stream()
                .map(AnnouncementBo::getId)
                .toList();
        Map<Long, List<ContentVariantVo>> variants = loadVariants(announcementIds);
        Map<Long, Long> recipientCounts = loadRecipientCounts(announcementIds);
        List<AnnouncementVo> items = page.getRecords().stream()
                .map(announcement -> toAdminVo(
                        announcement,
                        variants.getOrDefault(announcement.getId(), List.of()),
                        recipientCounts.getOrDefault(announcement.getId(), 0L)))
                .toList();
        return PageResult.of(page, items);
    }

    @Override
    public AnnouncementInfoVo getAnnouncementInfo(Long id) {
        AnnouncementBo announcement = requireAnnouncement(id);
        AnnouncementInfoVo result = new AnnouncementInfoVo();
        result.setId(announcement.getId());
        result.setEnabled(announcement.getEnabled());
        result.setScope(announcement.getScope());
        result.setVariants(loadVariants(List.of(id)).getOrDefault(id, List.of()));
        result.setRecipients(loadRecipients(id));
        return result;
    }

    /** 按区号与至少四位手机号前缀返回最多二十名候选客户，仅暴露选择所需身份字段。 */
    @Override
    public List<AnnouncementRecipientVo> searchRecipients(AnnouncementRecipientQueryDto dto) {
        String dialCode = dto == null ? null : dto.getDialCode();
        String phonePrefix = dto == null ? null : dto.getPhonePrefix();
        Preconditions.checkArgument(dialCode != null && dialCode.matches("[0-9]{1,3}"),
                i18nMessageService.get("system.content.announcement.recipientSearch.dialCodeInvalid"));
        Preconditions.checkArgument(phonePrefix != null && phonePrefix.matches("[0-9]{4,15}"),
                i18nMessageService.get("system.content.announcement.recipientSearch.invalid"));
        return customerService.lambdaQuery()
                .select(CustomerBo::getId, CustomerBo::getDialCode, CustomerBo::getPhone)
                .eq(CustomerBo::getDialCode, dialCode)
                .likeRight(CustomerBo::getPhone, phonePrefix)
                .orderByAsc(CustomerBo::getPhone)
                .orderByAsc(CustomerBo::getId)
                .last("LIMIT " + RECIPIENT_SEARCH_LIMIT)
                .list()
                .stream()
                .map(this::toRecipientVo)
                .toList();
    }

    /** 创建停用公告并同时保存完整语言内容与明确收件人，写入失败整体回滚。 */
    @Override
    @Transactional
    public void createAnnouncement(AnnouncementDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.content.announcement.required"));
        variantValidator.validate(dto.getVariants());
        Set<Long> recipientIds = validateRecipients(dto.getScope(), dto.getRecipientIds());
        AnnouncementBo announcement = new AnnouncementBo();
        announcement.setEnabled(false);
        announcement.setScope(dto.getScope());
        save(announcement);
        saveVariants(announcement.getId(), dto.getVariants());
        replaceRecipients(announcement.getId(), recipientIds);
    }

    /** 锁定公告后替换内容和收件人；启用期间可以调整定向收件人，但不得切换受众范围。 */
    @Override
    @Transactional
    public void updateAnnouncement(Long id, AnnouncementDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.content.announcement.required"));
        variantValidator.validate(dto.getVariants());
        Set<Long> recipientIds = validateRecipients(dto.getScope(), dto.getRecipientIds());
        AnnouncementBo announcement = requireAnnouncementForUpdate(id);
        // 此处已持有公告行锁，与启用共用锁范围，避免校验通过后被并发启用造成非法范围切换。
        Preconditions.checkCondition(
                !Boolean.TRUE.equals(announcement.getEnabled())
                        || announcement.getScope() == dto.getScope(),
                i18nMessageService.get("system.content.announcement.scope.enabled"));
        announcement.setScope(dto.getScope());
        announcementVariantDao.delete(Wrappers.<AnnouncementVariantBo>lambdaQuery()
                .eq(AnnouncementVariantBo::getAnnouncementId, id));
        saveVariants(id, dto.getVariants());
        replaceRecipients(id, recipientIds);
        updateById(announcement);
    }

    /** 锁定公告并仅在停用转启用时记录发布时间；同范围允许存在多个启用公告。 */
    @Override
    @Transactional
    public void enableAnnouncement(Long id) {
        AnnouncementBo announcement = requireAnnouncementForUpdate(id);
        if (Boolean.TRUE.equals(announcement.getEnabled())) {
            return;
        }
        if (announcement.getScope() == AnnouncementScope.SPECIFIC_CUSTOMERS) {
            long recipientCount = announcementRecipientDao.selectCount(
                    Wrappers.<AnnouncementRecipientBo>lambdaQuery()
                            .eq(AnnouncementRecipientBo::getAnnouncementId, id));
            Preconditions.checkCondition(recipientCount >= 1 && recipientCount <= MAX_RECIPIENTS,
                    i18nMessageService.get("system.content.announcement.recipients.required"));
        }
        announcement.setEnabled(true);
        announcement.setPublishedAt(Instant.now());
        updateById(announcement);
    }

    @Override
    @Transactional
    public void disableAnnouncement(Long id) {
        AnnouncementBo announcement = requireAnnouncementForUpdate(id);
        announcement.setEnabled(false);
        updateById(announcement);
    }

    /** 同一事务内物理移除从属收件人及语言行，再逻辑删除公告。 */
    @Override
    @Transactional
    public void removeAnnouncement(Long id) {
        requireAnnouncementForUpdate(id);
        announcementRecipientDao.delete(Wrappers.<AnnouncementRecipientBo>lambdaQuery()
                .eq(AnnouncementRecipientBo::getAnnouncementId, id));
        announcementVariantDao.delete(Wrappers.<AnnouncementVariantBo>lambdaQuery()
                .eq(AnnouncementVariantBo::getAnnouncementId, id));
        removeById(id);
    }

    /** 返回全部适用公告：定向消息在前，全体消息随后，各组按最近发布时间和主键倒序；匿名仅取全体消息。 */
    @Override
    @Transactional(readOnly = true)
    public List<AnnouncementDetailVo> getApplicableAnnouncements(Locale locale) {
        CustomerBo customer = customerContextService.findCurrentCustomerIfAuthenticated();
        List<AnnouncementBo> announcements = new ArrayList<>();
        if (customer != null) {
            announcements.addAll(findApplicableTargetedAnnouncements(customer.getId()));
        }
        announcements.addAll(lambdaQuery()
                .eq(AnnouncementBo::getEnabled, true)
                .eq(AnnouncementBo::getScope, AnnouncementScope.ALL_CUSTOMERS)
                .orderByDesc(AnnouncementBo::getPublishedAt)
                .orderByDesc(AnnouncementBo::getId)
                .list());
        if (announcements.isEmpty()) {
            return List.of();
        }
        Map<Long, List<ContentVariantVo>> variants = loadVariants(announcements.stream()
                .map(AnnouncementBo::getId)
                .toList());
        return announcements.stream()
                .map(announcement -> toDetailVo(
                        announcement,
                        localeResolver.resolve(
                                locale,
                                variants.getOrDefault(announcement.getId(), List.of()))))
                .toList();
    }

    private List<AnnouncementBo> findApplicableTargetedAnnouncements(Long customerId) {
        List<Long> announcementIds = announcementRecipientDao.selectList(
                        Wrappers.<AnnouncementRecipientBo>lambdaQuery()
                                .select(AnnouncementRecipientBo::getAnnouncementId)
                                .eq(AnnouncementRecipientBo::getCustomerId, customerId))
                .stream()
                .map(AnnouncementRecipientBo::getAnnouncementId)
                .distinct()
                .toList();
        if (announcementIds.isEmpty()) {
            return List.of();
        }
        return lambdaQuery()
                .in(AnnouncementBo::getId, announcementIds)
                .eq(AnnouncementBo::getEnabled, true)
                .eq(AnnouncementBo::getScope, AnnouncementScope.SPECIFIC_CUSTOMERS)
                .orderByDesc(AnnouncementBo::getPublishedAt)
                .orderByDesc(AnnouncementBo::getId)
                .list();
    }

    private Set<Long> validateRecipients(
            AnnouncementScope scope,
            List<Long> recipientIds) {
        Preconditions.checkArgument(scope != null,
                i18nMessageService.get("system.content.announcement.scope.required"));
        if (scope == AnnouncementScope.ALL_CUSTOMERS) {
            return Set.of();
        }
        Preconditions.checkArgument(recipientIds != null
                        && recipientIds.stream().noneMatch(Objects::isNull),
                i18nMessageService.get("system.content.announcement.recipients.required"));
        Set<Long> uniqueIds = new HashSet<>(recipientIds);
        Preconditions.checkArgument(!uniqueIds.isEmpty() && uniqueIds.size() <= MAX_RECIPIENTS,
                i18nMessageService.get("system.content.announcement.recipients.limit"));
        Preconditions.checkCondition(customerService.listByIds(uniqueIds).size() == uniqueIds.size(),
                i18nMessageService.get("system.content.announcement.recipients.notFound"));
        return Set.copyOf(uniqueIds);
    }

    private void replaceRecipients(Long announcementId, Set<Long> recipientIds) {
        Set<Long> oldIds = announcementRecipientDao.selectList(
                        Wrappers.<AnnouncementRecipientBo>lambdaQuery()
                                .select(AnnouncementRecipientBo::getCustomerId)
                                .eq(AnnouncementRecipientBo::getAnnouncementId, announcementId))
                .stream()
                .map(AnnouncementRecipientBo::getCustomerId)
                .collect(Collectors.toSet());
        Set<Long> removeIds = new HashSet<>(oldIds);
        removeIds.removeAll(recipientIds);
        if (!removeIds.isEmpty()) {
            announcementRecipientDao.delete(Wrappers.<AnnouncementRecipientBo>lambdaQuery()
                    .eq(AnnouncementRecipientBo::getAnnouncementId, announcementId)
                    .in(AnnouncementRecipientBo::getCustomerId, removeIds));
        }
        List<AnnouncementRecipientBo> additions = recipientIds.stream()
                .filter(recipientId -> !oldIds.contains(recipientId))
                .map(recipientId -> {
                    AnnouncementRecipientBo recipient = new AnnouncementRecipientBo();
                    recipient.setAnnouncementId(announcementId);
                    recipient.setCustomerId(recipientId);
                    return recipient;
                })
                .toList();
        if (!additions.isEmpty()) {
            announcementRecipientDao.insert(additions);
        }
    }

    private AnnouncementBo requireAnnouncement(Long id) {
        Preconditions.checkArgument(id != null,
                i18nMessageService.get("system.content.selection.required"));
        AnnouncementBo announcement = getById(id);
        Preconditions.checkCondition(announcement != null,
                i18nMessageService.get("system.content.announcement.notFound"));
        return announcement;
    }

    AnnouncementBo requireAnnouncementForUpdate(Long id) {
        Preconditions.checkArgument(id != null,
                i18nMessageService.get("system.content.selection.required"));
        AnnouncementBo announcement = lambdaQuery()
                .eq(AnnouncementBo::getId, id)
                .last("FOR UPDATE")
                .one();
        Preconditions.checkCondition(announcement != null,
                i18nMessageService.get("system.content.announcement.notFound"));
        return announcement;
    }

    private void saveVariants(Long announcementId, List<ContentVariantDto> variants) {
        for (ContentVariantDto source : variants) {
            AnnouncementVariantBo variant = new AnnouncementVariantBo();
            variant.setAnnouncementId(announcementId);
            variant.setLocale(source.getLocale());
            variant.setTitle(source.getTitle());
            variant.setBody(source.getBody());
            announcementVariantDao.insert(variant);
        }
    }

    private Map<Long, List<ContentVariantVo>> loadVariants(Collection<Long> announcementIds) {
        if (announcementIds.isEmpty()) {
            return Map.of();
        }
        return announcementVariantDao.selectList(Wrappers.<AnnouncementVariantBo>lambdaQuery()
                        .in(AnnouncementVariantBo::getAnnouncementId, announcementIds)
                        .orderByAsc(AnnouncementVariantBo::getLocale))
                .stream()
                .collect(Collectors.groupingBy(
                        AnnouncementVariantBo::getAnnouncementId,
                        Collectors.mapping(this::toVariantVo, Collectors.toList())));
    }

    private Map<Long, Long> loadRecipientCounts(Collection<Long> announcementIds) {
        if (announcementIds.isEmpty()) {
            return Map.of();
        }
        return announcementRecipientDao.selectList(
                        Wrappers.<AnnouncementRecipientBo>lambdaQuery()
                                .select(AnnouncementRecipientBo::getAnnouncementId)
                                .in(AnnouncementRecipientBo::getAnnouncementId, announcementIds))
                .stream()
                .collect(Collectors.groupingBy(
                        AnnouncementRecipientBo::getAnnouncementId,
                        Collectors.counting()));
    }

    private List<AnnouncementRecipientVo> loadRecipients(Long announcementId) {
        List<Long> customerIds = announcementRecipientDao.selectList(
                        Wrappers.<AnnouncementRecipientBo>lambdaQuery()
                                .select(AnnouncementRecipientBo::getCustomerId)
                                .eq(AnnouncementRecipientBo::getAnnouncementId, announcementId))
                .stream()
                .map(AnnouncementRecipientBo::getCustomerId)
                .distinct()
                .toList();
        if (customerIds.isEmpty()) {
            return List.of();
        }
        Map<Long, CustomerBo> customers = customerService.listByIds(customerIds)
                .stream()
                .collect(Collectors.toMap(CustomerBo::getId, Function.identity()));
        return customerIds.stream()
                .map(customers::get)
                .filter(Objects::nonNull)
                .map(this::toRecipientVo)
                .sorted(Comparator.comparing(AnnouncementRecipientVo::getDialCode)
                        .thenComparing(AnnouncementRecipientVo::getPhone)
                        .thenComparing(AnnouncementRecipientVo::getId))
                .toList();
    }

    private ContentVariantVo toVariantVo(AnnouncementVariantBo variant) {
        ContentVariantVo result = new ContentVariantVo();
        result.setLocale(variant.getLocale());
        result.setTitle(variant.getTitle());
        result.setBody(bodyHtmlProcessor.present(variant.getBody()));
        return result;
    }

    private AnnouncementRecipientVo toRecipientVo(CustomerBo customer) {
        AnnouncementRecipientVo result = new AnnouncementRecipientVo();
        result.setId(customer.getId());
        result.setDialCode(customer.getDialCode());
        result.setPhone(customer.getPhone());
        return result;
    }

    private AnnouncementDetailVo toDetailVo(
            AnnouncementBo announcement,
            ContentVariantVo variant) {
        AnnouncementDetailVo result = new AnnouncementDetailVo();
        result.setId(announcement.getId());
        result.setTitle(variant.getTitle());
        result.setBody(bodyHtmlProcessor.present(variant.getBody()));
        return result;
    }

    private AnnouncementVo toAdminVo(
            AnnouncementBo announcement,
            List<ContentVariantVo> variants,
            Long recipientCount) {
        AnnouncementVo result = new AnnouncementVo();
        BeanUtils.copyProperties(announcement, result);
        result.setRecipientCount(recipientCount.intValue());
        result.setVariants(variants.stream()
                .sorted(Comparator.comparing(ContentVariantVo::getLocale))
                .toList());
        return result;
    }
}
