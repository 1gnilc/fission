package {{basePackage}}.service;

import {{basePackage}}.entity.dto.Create{{resourceName}}Dto;
import {{basePackage}}.entity.dto.Update{{resourceName}}Dto;

public interface {{resourceName}}Service {
    Long create{{resourceName}}(Create{{resourceName}}Dto dto);

    void update{{resourceName}}(Update{{resourceName}}Dto dto);

    void remove{{resourceName}}(Long {{resourceVariable}}Id);
}
