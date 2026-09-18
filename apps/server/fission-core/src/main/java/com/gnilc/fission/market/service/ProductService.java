package com.gnilc.fission.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.market.entity.bo.ProductBo;
import com.gnilc.fission.market.entity.dto.ProductDto;
import com.gnilc.fission.market.entity.dto.ProductPageDto;
import com.gnilc.fission.market.entity.vo.ProductVo;

import java.util.List;
import java.util.Map;

/** 产品目录契约；已被订单引用的产品保留原经济参数，停用只影响新的购买。 */
public interface ProductService extends IService<ProductBo> {
    /** 校验分类、托管图片和经济参数，在分类行锁保护下创建产品。 */
    void create(ProductDto dto);
    /** 更新产品；分类与等级不可改变，有订单后期限、本金和日利率也不可改变。 */
    void update(ProductDto dto);
    /** 在产品行锁内确认无订单引用后物理删除。 */
    void remove(Long id);
    /** 按分类、名称和状态筛选管理目录，未提供请求时使用默认分页。 */
    PageResult<ProductVo> page(ProductPageDto dto);
    /** 返回目录中的产品，包括停用产品；是否可购买由购买入口再次校验。 */
    List<ProductVo> listProducts();
    /** 查询产品，不存在时以业务错误拒绝。 */
    ProductBo require(Long id);
    /** 查询并锁定产品；调用方必须在覆盖后续检查与写入的事务内使用。 */
    ProductBo requireForUpdate(Long id);
    /** 批量转换产品资料；未查到的产品不产生映射项，已查到产品的分类必须存在。 */
    Map<Long, ProductVo> findVoByIds(Iterable<Long> ids);
    /** 使用当前分类资料构造展示值，关联分类缺失时拒绝而不伪造名称。 */
    ProductVo toVo(ProductBo product);
}
