package {{basePackage}}.controller;

import {{basePackage}}.service.{{resourceName}}Service;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({{resourceName}}Controller.class)
class {{resourceName}}ControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private {{resourceName}}Service {{resourceVariable}}Service;

    @Test
    void create{{resourceName}}ReturnsTheGeneratedId() throws Exception {
        when({{resourceVariable}}Service.create{{resourceName}}(any())).thenReturn(101L);

        mockMvc.perform(post("/{{resourcePath}}")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"sample","name":"Sample"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data").value("101"));
    }
}
