package com.gnilc.novum.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.content.entity.bo.NewsBo;
import com.gnilc.novum.content.entity.dto.NewsDto;
import com.gnilc.novum.content.entity.dto.NewsPageDto;
import com.gnilc.novum.content.entity.vo.NewsDetailVo;
import com.gnilc.novum.content.entity.vo.NewsSummaryVo;
import com.gnilc.novum.content.entity.vo.NewsVo;

import java.util.Locale;

public interface NewsService extends IService<NewsBo> {
    PageResult<NewsVo> getNewsPage(NewsPageDto dto);
    void createNews(NewsDto dto);
    void updateNews(Long id, NewsDto dto);
    void enableNews(Long id);
    void disableNews(Long id);
    void setViewCount(Long id, Long viewCount);
    void removeNews(Long id);
    PageResult<NewsSummaryVo> getEnabledNewsPage(PageParams params, Locale locale);
    NewsDetailVo getEnabledNewsDetail(Long id, Locale locale);
}
