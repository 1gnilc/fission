package com.gnilc.fission.market.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.market.entity.bo.ProductBo;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

/** 产品行锁与专用物理删除操作；删除前的订单引用检查由产品业务事务负责。 */
@Mapper
public interface ProductDao extends BaseMapper<ProductBo> {
    /** 持有到调用方事务结束的产品行锁，同时恢复数据库 image 列与对象键属性的映射。 */
    @Select("SELECT * FROM nv_product WHERE id = #{id} AND del = 0 FOR UPDATE")
    @Results(@Result(column = "image", property = "imageObjectKey"))
    ProductBo selectByIdForUpdate(@Param("id") Long id);

    /** 物理删除正常产品记录；此方法本身不检查是否已有订单。 */
    @Delete("DELETE FROM nv_product WHERE id = #{id} AND del = 0")
    int hardDeleteById(@Param("id") Long id);
}
