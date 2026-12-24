package com.smartcampus.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger documentation metadata for SmartCampus REST APIs.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI smartCampusOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SmartCampus REST API")
                        .version("v1")
                        .description("Modular monolith API for SmartCampus — Phase 1 Foundation"));
    }
}
