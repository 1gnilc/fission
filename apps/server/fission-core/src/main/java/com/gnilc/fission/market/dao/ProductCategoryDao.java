package com.gnilc.fission.market.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.market.entity.bo.ProductCategoryBo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ProductCategoryDao extends BaseMapper<ProductCategoryBo> {
    @Select("SELECT * FROM nv_product_category WHERE id = #{id} AND del = 0 FOR UPDATE")
    ProductCategoryBo selectByIdForUpdate(@Param("id") Long id);

    @Delete("DELETE FROM nv_product_category WHERE id = #{id} AND del = 0")
    int hardDeleteById(@Param("id") Long id);
}
