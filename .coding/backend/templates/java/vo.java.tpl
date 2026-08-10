package {{basePackage}}.entity.vo;

import lombok.Data;

import java.time.Instant;

@Data
public class {{resourceName}}Vo {
    private Long id;

    private String code;

    private String name;

    private Instant createTime;

    private Instant updateTime;
}
