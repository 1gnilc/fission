package {{basePackage}}.entity.dto;

import com.example.support.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class {{resourceName}}PageDto extends PageParams {
    private String code;

    private String name;
}
