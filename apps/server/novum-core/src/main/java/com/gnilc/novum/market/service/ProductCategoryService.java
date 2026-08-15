package com.gnilc.novum.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.market.entity.bo.ProductCategoryBo;
import com.gnilc.novum.market.entity.dto.ProductCategoryDto;
import com.gnilc.novum.market.entity.vo.ProductCategoryVo;

import java.util.List;
import java.util.Map;

public interface ProductCategoryService extends IService<ProductCategoryBo> {
    void create(ProductCategoryDto dto);
    void update(ProductCategoryDto dto);
    void remove(Long id);
    List<ProductCategoryVo> listCategories();
    ProductCategoryBo require(Long id);
    ProductCategoryBo requireForUpdate(Long id);
    Map<Long, ProductCategoryBo> findByIds(Iterable<Long> ids);
}
