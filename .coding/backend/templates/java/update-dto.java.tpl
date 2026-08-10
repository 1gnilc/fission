package {{basePackage}}.entity.dto;

import lombok.Data;

@Data
public class Update{{resourceName}}Dto {
    private Long {{resourceVariable}}Id;

    private String code;

    private String name;
}
