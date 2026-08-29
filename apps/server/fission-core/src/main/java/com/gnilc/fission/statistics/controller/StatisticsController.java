package com.gnilc.fission.statistics.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.statistics.entity.dto.StatisticsOverviewDto;
import com.gnilc.fission.statistics.entity.dto.StatisticsRangeDto;
import com.gnilc.fission.statistics.entity.vo.StatisticsOverviewVo;
import com.gnilc.fission.statistics.entity.vo.StatisticsRangeVo;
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
    public R<StatisticsOverviewVo> getOverview(@RequestBody StatisticsOverviewDto dto) {
        return R.success(statisticsService.getOverview(dto));
    }

    /** 查询区间汇总和趋势。 */
    @PostMapping("/range")
    public R<StatisticsRangeVo> getRange(@RequestBody StatisticsRangeDto dto) {
        return R.success(statisticsService.getRange(dto));
    }
}
