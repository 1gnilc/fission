package com.gnilc.fission.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.market.entity.bo.ProductCategoryBo;
import com.gnilc.fission.market.entity.dto.ProductCategoryDto;
import com.gnilc.fission.market.entity.vo.ProductCategoryVo;

import java.util.List;
import java.util.Map;

/** 产品分类维护契约；分类与产品通过业务事务协调引用，不依赖数据库外键。 */
public interface ProductCategoryService extends IService<ProductCategoryBo> {
    /** 校验名称与原始业务编码后创建分类，不自动修改输入的空白或大小写。 */
    void create(ProductCategoryDto dto);
    /** 更新分类；已有产品引用时，分类编码必须保持不变。 */
    void update(ProductCategoryDto dto);
    /** 锁定分类并确认无产品引用后物理删除。 */
    void remove(Long id);
    /** 返回当前分类列表。 */
    List<ProductCategoryVo> listCategories();
    /** 查询分类，不存在时以业务错误拒绝。 */
    ProductCategoryBo require(Long id);
    /** 在调用方事务内锁定分类，保护产品创建与分类更新、删除之间的检查顺序。 */
    ProductCategoryBo requireForUpdate(Long id);
    /** 批量查询已存在的分类，未查到的 ID 不产生映射项。 */
    Map<Long, ProductCategoryBo> findByIds(Iterable<Long> ids);
}
