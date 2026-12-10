package com.example.banking.common.config;

import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.example.banking.common.security.Caller;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * OpenAPI (Swagger) documentation for the API.
 * <p>
 * springdoc scans the controllers at startup and builds an OpenAPI description from their
 * mappings, parameters, request bodies and Bean Validation constraints. It is served as JSON at
 * {@code /v3/api-docs} and as an interactive page at {@code /swagger-ui.html}.
 * <p>
 * This class adds what springdoc cannot work out by itself: the API's title and description, and
 * the fact that requests are authenticated with a JWT. Declaring the {@code bearerAuth} scheme gives
 * Swagger UI an <b>Authorize</b> button: paste the {@code accessToken} from the login response there
 * and every request made from the page carries it.
 */
@Configuration
public class OpenApiConfig {

    /** Name of the security scheme, referenced by the global requirement below. */
    private static final String BEARER_SCHEME = "bearerAuth";

    static {
        // Controllers receive the current user as a Caller parameter, resolved from the JWT by
        // CallerArgumentResolver. Clients never send it, so it must not appear in the documentation.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Caller.class);
    }

    /**
     * @return the API description: general information, the JWT scheme, and a requirement that
     *         applies it to every endpoint (the public auth endpoints opt out in AuthController)
     */
    @Bean
    public OpenAPI bankingOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Smart Banking API")
                        .version("1.0")
                        .description("""
                                Customers register, log in, open savings or current accounts and move money; \
                                staff can view everything and freeze accounts.

                                **To try it:** call `POST /api/auth/register`, then `POST /api/auth/login`, \
                                copy the `accessToken`, click **Authorize** and paste it. \
                                Staff login: `admin@smartbank.example` / `Admin@12345`.

                                Errors are returned as RFC 9457 problem details (`title`, `status`, `detail`, \
                                and `errors` for validation failures)."""))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("The accessToken returned by POST /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}
