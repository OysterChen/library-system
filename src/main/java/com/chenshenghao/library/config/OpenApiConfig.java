package com.chenshenghao.library.config;

import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档配置（OpenAPI 3）。
 * 访问地址：
 *   Knife4j    http://localhost:8080/doc.html
 *   Swagger UI http://localhost:8080/swagger-ui/index.html
 *   JSON       http://localhost:8080/v3/api-docs
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI libraryOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("图书管理系统 API")
                        .description("基于 Spring Boot 3.5 + MyBatis-Plus 的图书借阅管理系统接口文档")
                        .version("v1.0.0")
                        .contact(new Contact().name("陈圣濠"))
                        .license(new License().name("MIT")))
                .externalDocs(new ExternalDocumentation()
                        .description("项目 README")
                        .url("https://github.com/"));
    }
}
