package com.gnilc.fission.statistics.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.statistics.model.StatisticsOverviewVo;
import com.gnilc.fission.statistics.model.StatisticsRangeVo;
import com.gnilc.fission.statistics.query.StatisticsOverviewQueryDto;
import com.gnilc.fission.statistics.query.StatisticsRangeQueryDto;
import com.gnilc.fission.statistics.service.StatisticsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 运营统计 API。 */
@RestController
@RequestMapping("/statistics")
public class StatisticsController {
    private final StatisticsService statisticsService;

    /** 创建运营统计 Controller。 */
    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    /** 查询经营概览。 */
    @PostMapping("/overview")
    public R<StatisticsOverviewVo> getOverview(@RequestBody StatisticsOverviewQueryDto query) {
        return R.success(statisticsService.getOverview(query));
    }

    /** 查询区间汇总和趋势。 */
    @PostMapping("/range")
    public R<StatisticsRangeVo> getRange(@RequestBody StatisticsRangeQueryDto query) {
        return R.success(statisticsService.getRange(query));
    }
}
