package com.gnilc.fission.market.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.market.entity.bo.ProductBo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ProductDao extends BaseMapper<ProductBo> {
    @Select("SELECT * FROM nv_product WHERE id = #{id} AND del = 0 FOR UPDATE")
    @Results(@Result(column = "image", property = "imageObjectKey"))
    ProductBo selectByIdForUpdate(@Param("id") Long id);

    @Delete("DELETE FROM nv_product WHERE id = #{id} AND del = 0")
    int hardDeleteById(@Param("id") Long id);
}
