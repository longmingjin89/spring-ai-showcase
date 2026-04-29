package com.showcase.platform.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring AI Showcase API")
                        .version("v1")
                        .description("Enterprise-grade multi-domain platform with AI orchestration, Kafka events, and circuit breakers.")
                        .contact(new Contact().name("Ariel Peña").email("olafpena@gmail.com")));
    }
}
