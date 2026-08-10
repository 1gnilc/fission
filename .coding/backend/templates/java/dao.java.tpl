package {{basePackage}}.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import {{basePackage}}.entity.bo.{{resourceName}}Bo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface {{resourceName}}Dao extends BaseMapper<{{resourceName}}Bo> {
}
