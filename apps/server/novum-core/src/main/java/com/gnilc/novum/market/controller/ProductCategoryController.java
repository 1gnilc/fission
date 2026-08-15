package com.gnilc.novum.market.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.market.entity.dto.ProductCategoryDto;
import com.gnilc.novum.market.entity.vo.ProductCategoryVo;
import com.gnilc.novum.market.service.ProductCategoryService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/market/category")
public class ProductCategoryController {
    private final ProductCategoryService categoryService;

    public ProductCategoryController(ProductCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PostMapping("/create")
    public R<?> create(@RequestBody ProductCategoryDto dto) {
        categoryService.create(dto);
        return R.success();
    }

    @PostMapping("/update")
    public R<?> update(@RequestBody ProductCategoryDto dto) {
        categoryService.update(dto);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> remove(@PathVariable("id") Long id) {
        categoryService.remove(id);
        return R.success();
    }

    @PostMapping("/list")
    public R<List<ProductCategoryVo>> list() {
        return R.success(categoryService.listCategories());
    }
}
