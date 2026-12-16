package com.gnilc.fission.market.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.market.entity.dto.ProductDto;
import com.gnilc.fission.market.entity.dto.ProductPageDto;
import com.gnilc.fission.market.entity.vo.AdminProductVo;
import com.gnilc.fission.market.entity.vo.ProductVo;
import com.gnilc.fission.market.service.ProductService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/market/product")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping("/create")
    public R<?> create(@RequestBody ProductDto dto) {
        productService.create(dto);
        return R.success();
    }

    @PostMapping("/update")
    public R<?> update(@RequestBody ProductDto dto) {
        productService.update(dto);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> remove(@PathVariable("id") Long id) {
        productService.remove(id);
        return R.success();
    }

    @PostMapping("/page")
    public R<PageResult<AdminProductVo>> page(@RequestBody ProductPageDto dto) {
        return R.success(productService.page(dto));
    }

    @PostMapping("/list")
    public R<List<ProductVo>> list() {
        return R.success(productService.listProducts());
    }
}
