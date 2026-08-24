package com.gnilc.fission.content.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.dto.NewsPageDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface NewsDao extends BaseMapper<NewsBo> {
    IPage<NewsBo> selectAdminPage(IPage<NewsBo> page, @Param("query") NewsPageDto query);

    @Update("""
            UPDATE nv_news
            SET view_count = LAST_INSERT_ID(view_count + 1),
                update_time = UTC_TIMESTAMP(6)
            WHERE id = #{id} AND enabled = 1 AND del = 0
            """)
    int incrementEnabledViewCount(@Param("id") Long id);

    @Select("SELECT LAST_INSERT_ID()")
    long selectLastIncrementedViewCount();
}
