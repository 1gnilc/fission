package com.gnilc.fission.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.market.entity.bo.ProductBo;
import com.gnilc.fission.market.entity.dto.ProductDto;
import com.gnilc.fission.market.entity.dto.ProductPageDto;
import com.gnilc.fission.market.entity.vo.AdminProductVo;
import com.gnilc.fission.market.entity.vo.ProductVo;

import java.util.List;
import java.util.Map;

public interface ProductService extends IService<ProductBo> {
    void create(ProductDto dto);
    void update(ProductDto dto);
    void remove(Long id);
    PageResult<AdminProductVo> page(ProductPageDto dto);
    List<ProductVo> listProducts();
    ProductBo require(Long id);
    ProductBo requireForUpdate(Long id);
    Map<Long, ProductVo> findVoByIds(Iterable<Long> ids);
    ProductVo toVo(ProductBo product);
}
