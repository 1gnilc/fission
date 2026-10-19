package com.gnilc.fission.customer.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.dto.CustomerDescendantPageDto;
import com.gnilc.fission.customer.entity.vo.CustomerDescendantVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Customer Administration 的全深度 Customer Descendant 查询。 */
@Service
public class CustomerDescendantService {
    private static final int PARENT_BATCH_SIZE = 1000;

    private final CustomerDao customerDao;
    private final CustomerContextService customerContextService;
    private final I18nMessageService i18nMessageService;

    public CustomerDescendantService(
            CustomerDao customerDao,
            CustomerContextService customerContextService,
            I18nMessageService i18nMessageService) {
        this.customerDao = customerDao;
        this.customerContextService = customerContextService;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<CustomerDescendantVo> getPage(CustomerDescendantPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.customer.team.query.required"));
        customerContextService.requireCustomer(dto.getCustomerId());
        IPage<CustomerDescendantVo> page = dto.getPage();
        long offset = page.offset();
        long total = 0;
        int depth = 1;
        List<Long> frontier = List.of(dto.getCustomerId());
        Map<Long, Integer> selectedDepths = new LinkedHashMap<>();
        while (!frontier.isEmpty()) {
            List<Long> children = new ArrayList<>();
            for (int start = 0; start < frontier.size(); start += PARENT_BATCH_SIZE) {
                children.addAll(customerDao.selectChildIds(frontier.subList(
                        start, Math.min(frontier.size(), start + PARENT_BATCH_SIZE))));
            }
            children.sort(Comparator.naturalOrder());
            for (Long id : children) {
                if (total >= offset && selectedDepths.size() < page.getSize()) {
                    selectedDepths.put(id, depth);
                }
                total++;
            }
            frontier = children;
            depth++;
        }
        List<CustomerDescendantVo> rows = selectedDepths.isEmpty()
                ? new ArrayList<>()
                : customerDao.selectDescendants(new ArrayList<>(selectedDepths.keySet()));
        rows.forEach(row -> row.setDepth(selectedDepths.get(row.getId())));
        rows.sort(Comparator.comparing(CustomerDescendantVo::getDepth)
                .thenComparing(CustomerDescendantVo::getId));
        page.setRecords(rows);
        page.setTotal(total);
        return PageResult.of(page);
    }
}
