package com.gnilc.fission.content.controller;

import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.content.entity.dto.NewsDto;
import com.gnilc.fission.content.entity.dto.NewsQueryDto;
import com.gnilc.fission.content.entity.dto.NewsViewCountDto;
import com.gnilc.fission.content.entity.vo.NewsDetailVo;
import com.gnilc.fission.content.entity.vo.NewsSummaryVo;
import com.gnilc.fission.content.entity.vo.NewsVo;
import com.gnilc.fission.content.service.NewsService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

/** 新闻管理和客户可见新闻查询入口，公开详情读取会增加浏览量。 */
@RestController
@RequestMapping("/news")
public class NewsController {
    private final NewsService newsService;

    public NewsController(NewsService newsService) {
        this.newsService = newsService;
    }

    @PostMapping("/page")
    public R<PageResult<NewsVo>> getNewsPage(@RequestBody NewsQueryDto query) {
        return R.success(newsService.getNewsPage(query));
    }

    @PostMapping("/create")
    public R<?> createNews(@RequestBody NewsDto dto) {
        newsService.createNews(dto);
        return R.success();
    }

    @PostMapping("/update/{id}")
    public R<?> updateNews(@PathVariable("id") Long id, @RequestBody NewsDto dto) {
        newsService.updateNews(id, dto);
        return R.success();
    }

    @PostMapping("/enable/{id}")
    public R<?> enableNews(@PathVariable("id") Long id) {
        newsService.enableNews(id);
        return R.success();
    }

    @PostMapping("/disable/{id}")
    public R<?> disableNews(@PathVariable("id") Long id) {
        newsService.disableNews(id);
        return R.success();
    }

    @PostMapping("/view-count/{id}")
    public R<?> setViewCount(
            @PathVariable("id") Long id,
            @RequestBody NewsViewCountDto dto) {
        newsService.setViewCount(id, dto == null ? null : dto.getViewCount());
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> removeNews(@PathVariable("id") Long id) {
        newsService.removeNews(id);
        return R.success();
    }

    @PostMapping("/enabled/page")
    public R<PageResult<NewsSummaryVo>> getEnabledNewsPage(
            @RequestBody PageParams params,
            Locale locale) {
        return R.success(newsService.getEnabledNewsPage(params, locale));
    }

    @PostMapping("/enabled/detail/{id}")
    public R<NewsDetailVo> getEnabledNewsDetail(
            @PathVariable("id") Long id,
            Locale locale) {
        return R.success(newsService.getEnabledNewsDetail(id, locale));
    }
}
