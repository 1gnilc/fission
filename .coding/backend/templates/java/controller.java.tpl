package {{basePackage}}.controller;

import {{basePackage}}.entity.dto.Create{{resourceName}}Dto;
import {{basePackage}}.entity.dto.Update{{resourceName}}Dto;
import {{basePackage}}.service.{{resourceName}}Service;
import com.example.support.ApiResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/{{resourcePath}}")
public class {{resourceName}}Controller {
    private final {{resourceName}}Service {{resourceVariable}}Service;

    public {{resourceName}}Controller({{resourceName}}Service {{resourceVariable}}Service) {
        this.{{resourceVariable}}Service = {{resourceVariable}}Service;
    }

    @PostMapping
    public ApiResponse<Long> create{{resourceName}}(@RequestBody Create{{resourceName}}Dto dto) {
        return ApiResponse.success({{resourceVariable}}Service.create{{resourceName}}(dto));
    }

    @PutMapping("/{{{resourceVariable}}Id}")
    public ApiResponse<Void> update{{resourceName}}(
            @PathVariable Long {{resourceVariable}}Id,
            @RequestBody Update{{resourceName}}Dto dto) {
        dto.set{{resourceName}}Id({{resourceVariable}}Id);
        {{resourceVariable}}Service.update{{resourceName}}(dto);
        return ApiResponse.success();
    }

    @DeleteMapping("/{{{resourceVariable}}Id}")
    public ApiResponse<Void> remove{{resourceName}}(@PathVariable Long {{resourceVariable}}Id) {
        {{resourceVariable}}Service.remove{{resourceName}}({{resourceVariable}}Id);
        return ApiResponse.success();
    }
}
