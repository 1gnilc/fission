package {{basePackage}}.dao;

import com.baomidou.mybatisplus.test.autoconfigure.MybatisPlusTest;
import {{basePackage}}.entity.bo.{{resourceName}}Bo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@MybatisPlusTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class {{resourceName}}MapperIT {
    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("{{mysqlImage}}");

    @Autowired
    private {{resourceName}}Dao {{resourceVariable}}Dao;

    @Test
    void mapperPersistsItsProductionTableMapping() {
        {{resourceName}}Bo {{resourceVariable}} = new {{resourceName}}Bo();
        {{resourceVariable}}.setCode("sample");
        {{resourceVariable}}.setName("Sample");

        {{resourceVariable}}Dao.insert({{resourceVariable}});

        assertThat({{resourceVariable}}Dao.selectById({{resourceVariable}}.getId()))
                .returns("sample", {{resourceName}}Bo::getCode)
                .returns("Sample", {{resourceName}}Bo::getName);
    }
}
