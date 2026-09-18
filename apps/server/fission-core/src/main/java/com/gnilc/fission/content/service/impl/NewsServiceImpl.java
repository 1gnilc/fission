package com.gnilc.fission.content.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.content.dao.NewsDao;
import com.gnilc.fission.content.dao.NewsVariantDao;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.bo.NewsVariantBo;
import com.gnilc.fission.content.entity.dto.ContentVariantDto;
import com.gnilc.fission.content.entity.dto.NewsDto;
import com.gnilc.fission.content.entity.dto.NewsQueryDto;
import com.gnilc.fission.content.entity.vo.ContentVariantVo;
import com.gnilc.fission.content.entity.vo.NewsDetailVo;
import com.gnilc.fission.content.entity.vo.NewsSummaryVo;
import com.gnilc.fission.content.entity.vo.NewsVo;
import com.gnilc.fission.content.service.NewsService;
import com.gnilc.fission.content.support.ContentBodyHtmlProcessor;
import com.gnilc.fission.content.support.ContentLocaleResolver;
import com.gnilc.fission.content.support.ContentVariantValidator;
import com.gnilc.fission.image.service.ImageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** 管理新闻与从属语言版本，负责公开详情浏览量的原子累加。 */
@Service
public class NewsServiceImpl extends ServiceImpl<NewsDao, NewsBo> implements NewsService {
    private static final String NEWS_AUTHOR = "Quality Integration";

    private final NewsVariantDao newsVariantDao;
    private final ImageService imageService;
    private final ContentVariantValidator variantValidator;
    private final ContentLocaleResolver localeResolver;
    private final ContentBodyHtmlProcessor bodyHtmlProcessor;
    private final I18nMessageService i18nMessageService;

    public NewsServiceImpl(
            NewsVariantDao newsVariantDao,
            ImageService imageService,
            ContentVariantValidator variantValidator,
            ContentLocaleResolver localeResolver,
            ContentBodyHtmlProcessor bodyHtmlProcessor,
            I18nMessageService i18nMessageService) {
        this.newsVariantDao = newsVariantDao;
        this.imageService = imageService;
        this.variantValidator = variantValidator;
        this.localeResolver = localeResolver;
        this.bodyHtmlProcessor = bodyHtmlProcessor;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public PageResult<NewsVo> getNewsPage(NewsQueryDto query) {
        if (query == null) {
            query = new NewsQueryDto();
        }
        Preconditions.checkArgument(query.getPublicationTimeFrom() == null
                        || query.getPublicationTimeTo() == null
                        || !query.getPublicationTimeFrom().isAfter(
                        query.getPublicationTimeTo()),
                i18nMessageService.get(
                        "system.content.news.publicationTime.range.invalid"));
        IPage<NewsVo> page = baseMapper.selectNewsPage(query.getPage(), query);
        Map<Long, List<ContentVariantVo>> variants = loadVariants(
                page.getRecords().stream().map(NewsVo::getId).toList());
        for (NewsVo news : page.getRecords()) {
            news.setVariants(variants.getOrDefault(news.getId(), List.of()).stream()
                    .sorted(Comparator.comparing(ContentVariantVo::getLocale))
                    .toList());
        }
        return PageResult.of(page, page.getRecords());
    }

    @Override
    @Transactional
    public void createNews(NewsDto dto) {
        validate(dto);
        NewsBo news = new NewsBo();
        news.setCoverImageObjectKey(dto.getCoverImageObjectKey());
        news.setPublicationTime(dto.getPublicationTime());
        news.setViewCount(0L);
        news.setEnabled(false);
        save(news);
        saveVariants(news.getId(), dto.getVariants());
    }

    /** 整体更新新闻资料与全部语言版本；遗漏语言会移除，任一步失败均回滚。 */
    @Override
    @Transactional
    public void updateNews(Long id, NewsDto dto) {
        NewsBo news = requireNews(id);
        validate(dto);
        news.setCoverImageObjectKey(dto.getCoverImageObjectKey());
        news.setPublicationTime(dto.getPublicationTime());
        updateById(news);
        newsVariantDao.delete(Wrappers.<NewsVariantBo>lambdaQuery()
                .eq(NewsVariantBo::getNewsId, id));
        saveVariants(id, dto.getVariants());
    }

    @Override
    @Transactional
    public void enableNews(Long id) {
        NewsBo news = requireNews(id);
        news.setEnabled(true);
        updateById(news);
    }

    @Override
    @Transactional
    public void disableNews(Long id) {
        NewsBo news = requireNews(id);
        news.setEnabled(false);
        updateById(news);
    }

    @Override
    @Transactional
    public void setViewCount(Long id, Long viewCount) {
        requireNews(id);
        Preconditions.checkArgument(viewCount != null && viewCount >= 0,
                i18nMessageService.get("system.content.news.viewCount.invalid"));
        boolean updated = lambdaUpdate()
                .eq(NewsBo::getId, id)
                .set(NewsBo::getViewCount, viewCount)
                .update();
        Preconditions.checkError(updated, i18nMessageService.get("system.content.news.updateFailed"));
    }

    /** 删除前确认新闻存在，在同一事务内物理删除从属语言行并逻辑删除新闻记录。 */
    @Override
    @Transactional
    public void removeNews(Long id) {
        requireNews(id);
        newsVariantDao.delete(Wrappers.<NewsVariantBo>lambdaQuery()
                .eq(NewsVariantBo::getNewsId, id));
        removeById(id);
    }

    @Override
    public PageResult<NewsSummaryVo> getEnabledNewsPage(PageParams params, Locale locale) {
        PageParams query = params == null ? new PageParams() : params;
        IPage<NewsBo> page = lambdaQuery()
                .eq(NewsBo::getEnabled, true)
                .orderByDesc(NewsBo::getPublicationTime, NewsBo::getId)
                .page(query.getPage());
        Map<Long, List<ContentVariantVo>> variants = loadVariants(
                page.getRecords().stream().map(NewsBo::getId).toList());
        List<NewsSummaryVo> items = page.getRecords().stream()
                .map(news -> toSummaryVo(news,
                        localeResolver.resolve(locale, variants.getOrDefault(news.getId(), List.of()))))
                .toList();
        return PageResult.of(page, items);
    }

    /** 仅读取启用新闻；每次成功详情查询原子增加一次浏览量，并返回本次递增值。 */
    @Override
    @Transactional
    public NewsDetailVo getEnabledNewsDetail(Long id, Locale locale) {
        Preconditions.checkArgument(id != null, i18nMessageService.get("system.content.selection.required"));
        int updated = baseMapper.incrementEnabledViewCount(id);
        Preconditions.checkCondition(updated == 1, i18nMessageService.get("system.content.news.unavailable"));
        // LAST_INSERT_ID 是连接局部值；递增和取值必须留在同一事务连接，避免把他人的浏览次数当成本次结果。
        long viewCount = baseMapper.selectLastIncrementedViewCount();
        NewsBo news = getById(id);
        List<ContentVariantVo> variants = loadVariants(List.of(id)).getOrDefault(id, List.of());
        ContentVariantVo variant = localeResolver.resolve(locale, variants);

        NewsDetailVo result = new NewsDetailVo();
        result.setId(news.getId());
        result.setCoverImageObjectKey(news.getCoverImageObjectKey());
        result.setTitle(variant.getTitle());
        result.setAuthor(NEWS_AUTHOR);
        result.setBody(bodyHtmlProcessor.present(variant.getBody()));
        result.setPublicationTime(news.getPublicationTime());
        result.setViewCount(viewCount);
        return result;
    }

    private void validate(NewsDto dto) {
        Preconditions.checkArgument(dto != null, i18nMessageService.get("system.content.news.required"));
        Preconditions.checkArgument(imageService.isReady(dto.getCoverImageObjectKey()),
                i18nMessageService.get("system.content.image.invalid"));
        Preconditions.checkArgument(dto.getPublicationTime() != null,
                i18nMessageService.get("system.content.news.publicationTime.required"));
        variantValidator.validate(dto.getVariants());
    }

    private NewsBo requireNews(Long id) {
        Preconditions.checkArgument(id != null, i18nMessageService.get("system.content.selection.required"));
        NewsBo news = getById(id);
        Preconditions.checkCondition(news != null, i18nMessageService.get("system.content.news.notFound"));
        return news;
    }

    private void saveVariants(Long newsId, List<ContentVariantDto> variants) {
        for (ContentVariantDto source : variants) {
            NewsVariantBo variant = new NewsVariantBo();
            variant.setNewsId(newsId);
            variant.setLocale(source.getLocale());
            variant.setTitle(source.getTitle());
            variant.setBody(source.getBody());
            newsVariantDao.insert(variant);
        }
    }

    private Map<Long, List<ContentVariantVo>> loadVariants(Collection<Long> newsIds) {
        if (newsIds.isEmpty()) {
            return Map.of();
        }
        return newsVariantDao.selectList(Wrappers.<NewsVariantBo>lambdaQuery()
                        .in(NewsVariantBo::getNewsId, newsIds)
                        .orderByAsc(NewsVariantBo::getLocale))
                .stream()
                .collect(Collectors.groupingBy(
                        NewsVariantBo::getNewsId,
                        Collectors.mapping(this::toVariantVo, Collectors.toList())));
    }

    private ContentVariantVo toVariantVo(NewsVariantBo variant) {
        ContentVariantVo result = new ContentVariantVo();
        result.setLocale(variant.getLocale());
        result.setTitle(variant.getTitle());
        result.setBody(bodyHtmlProcessor.present(variant.getBody()));
        return result;
    }

    private NewsSummaryVo toSummaryVo(NewsBo news, ContentVariantVo variant) {
        NewsSummaryVo result = new NewsSummaryVo();
        result.setId(news.getId());
        result.setCoverImageObjectKey(news.getCoverImageObjectKey());
        result.setTitle(variant.getTitle());
        result.setPublicationTime(news.getPublicationTime());
        result.setViewCount(news.getViewCount());
        return result;
    }
}
