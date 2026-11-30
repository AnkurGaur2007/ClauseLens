package com.clauselens.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/** OpenAPI metadata. The live spec is served at /v3/api-docs, Swagger UI at /swagger-ui.html. */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "ClauseLens API",
                version = "0.1.0",
                description = """
                        ClauseLens explains why agreement language is hard to read. It reports linguistic
                        complexity only: it does not judge legality, fairness, or enforceability, and it is
                        not legal advice.""",
                contact = @Contact(name = "ClauseLens project")))
@SecurityScheme(
        name = "sessionCookie",
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.COOKIE,
        paramName = "cl_session",
        description = "HttpOnly JWT session cookie issued by /api/auth/login.")
public class OpenApiConfig {
}
