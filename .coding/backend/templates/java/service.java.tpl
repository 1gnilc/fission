package {{basePackage}}.service;

import {{basePackage}}.entity.dto.{{resourceName}}Dto;

public interface {{resourceName}}Service {
    Long create{{resourceName}}({{resourceName}}Dto dto);

    void update{{resourceName}}({{resourceName}}Dto dto);

    void remove{{resourceName}}(Long {{resourceVariable}}Id);
}
