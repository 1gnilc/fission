package com.gnilc.novum.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.market.entity.bo.ProductBo;
import com.gnilc.novum.market.entity.dto.ProductDto;
import com.gnilc.novum.market.entity.dto.ProductPageDto;
import com.gnilc.novum.market.entity.vo.ProductVo;

import java.util.List;
import java.util.Map;

public interface ProductService extends IService<ProductBo> {
    void create(ProductDto dto);
    void update(ProductDto dto);
    void remove(Long id);
    PageResult<ProductVo> page(ProductPageDto dto);
    List<ProductVo> listProducts();
    ProductBo require(Long id);
    ProductBo requireForUpdate(Long id);
    Map<Long, ProductVo> findVoByIds(Iterable<Long> ids);
    ProductVo toVo(ProductBo product);
}
