package com.augustokonzen.onlinebanking.shared;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI onlineBankingOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Online Banking API")
                .description("Transferências entre contas, extrato de movimentações e notificações.")
                .version("1.0.0"));
    }
}
