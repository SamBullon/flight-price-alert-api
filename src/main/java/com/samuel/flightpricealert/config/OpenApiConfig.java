package com.samuel.flightpricealert.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Flight Price Alert API")
                .description("""
                    A production-grade REST API for monitoring flight prices and triggering alerts.
                    
                    **How it works:**
                    1. User creates an alert with an origin, destination, and target price.
                    2. The system monitors current market prices for that route.
                    3. When the price drops at or below the target, an event is published to Kafka.
                    4. Downstream consumers (notifications, email) deliver the alert.
                    
                    **Auth:** Pass user identity via `X-User-Id` header (JWT-based in production).
                    """)
                .version("1.0.0")
                .contact(new Contact()
                    .name("Samuel Bullon")
                    .url("https://github.com/samuelbullon"))
                .license(new License().name("MIT")))
            .servers(List.of(
                new Server().url("http://localhost:8080").description("Local development")
            ));
    }
}
