package com.gnilc.fission.lottery.controller;

import com.gnilc.common.utils.R;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.lottery.entity.dto.LotteryEntryPageDto;
import com.gnilc.fission.lottery.entity.vo.LotteryEntryVo;
import com.gnilc.fission.lottery.entity.vo.LotteryActivityVo;
import com.gnilc.fission.lottery.entity.vo.LotteryPublishedVo;
import com.gnilc.fission.lottery.service.LotteryQueryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lottery")
public class LotteryCustomerController {
    private final LotteryQueryService queries;

    public LotteryCustomerController(LotteryQueryService queries) {
        this.queries = queries;
    }

    @PostMapping("/published")
    public R<LotteryPublishedVo> published() {
        return R.success(queries.published());
    }

    @PostMapping("/current")
    public R<LotteryActivityVo> current() {
        return R.success(queries.current());
    }

    @PostMapping("/my-entry/page")
    public R<PageResult<LotteryEntryVo>> myEntries(@RequestBody LotteryEntryPageDto query) {
        return R.success(queries.myEntries(query));
    }
}
