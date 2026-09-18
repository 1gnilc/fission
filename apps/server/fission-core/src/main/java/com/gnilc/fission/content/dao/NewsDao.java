package com.gnilc.fission.content.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.dto.NewsQueryDto;
import com.gnilc.fission.content.entity.vo.NewsVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 新闻分页查询及浏览次数原子递增映射，连接局部的递增结果供同一事务读取。 */
@Mapper
public interface NewsDao extends BaseMapper<NewsBo> {
    IPage<NewsVo> selectNewsPage(IPage<NewsVo> page, @Param("query") NewsQueryDto query);

    @Update("""
            UPDATE nv_news
            SET view_count = LAST_INSERT_ID(view_count + 1),
                update_time = UTC_TIMESTAMP(6)
            WHERE id = #{id} AND enabled = 1 AND del = 0
            """)
    int incrementEnabledViewCount(@Param("id") Long id);

    /** 读取当前数据库连接最近一次原子递增的浏览量，必须紧接同连接的递增调用。 */
    @Select("SELECT LAST_INSERT_ID()")
    long selectLastIncrementedViewCount();
}
