package com.gnilc.fission.market.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.market.entity.dto.ProductCategoryDto;
import com.gnilc.fission.market.entity.vo.ProductCategoryVo;
import com.gnilc.fission.market.service.ProductCategoryService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/market/category")
public class ProductCategoryController {
    private final ProductCategoryService productCategoryService;

    public ProductCategoryController(ProductCategoryService productCategoryService) {
        this.productCategoryService = productCategoryService;
    }

    @PostMapping("/create")
    public R<?> create(@RequestBody ProductCategoryDto dto) {
        productCategoryService.create(dto);
        return R.success();
    }

    @PostMapping("/update")
    public R<?> update(@RequestBody ProductCategoryDto dto) {
        productCategoryService.update(dto);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> remove(@PathVariable("id") Long id) {
        productCategoryService.remove(id);
        return R.success();
    }

    @PostMapping("/list")
    public R<List<ProductCategoryVo>> list() {
        return R.success(productCategoryService.listCategories());
    }
}
