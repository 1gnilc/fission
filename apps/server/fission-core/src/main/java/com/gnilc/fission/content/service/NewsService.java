package com.gnilc.fission.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.dto.NewsDto;
import com.gnilc.fission.content.entity.dto.NewsQueryDto;
import com.gnilc.fission.content.entity.vo.NewsDetailVo;
import com.gnilc.fission.content.entity.vo.NewsSummaryVo;
import com.gnilc.fission.content.entity.vo.NewsVo;

import java.util.Locale;

/** 管理新闻与从属语言版本，负责公开详情浏览量的原子累加。 */
public interface NewsService extends IService<NewsBo> {
    PageResult<NewsVo> getNewsPage(NewsQueryDto query);
    void createNews(NewsDto dto);
    void updateNews(Long id, NewsDto dto);
    void enableNews(Long id);
    void disableNews(Long id);
    void setViewCount(Long id, Long viewCount);
    void removeNews(Long id);
    PageResult<NewsSummaryVo> getEnabledNewsPage(PageParams params, Locale locale);
    NewsDetailVo getEnabledNewsDetail(Long id, Locale locale);
}
