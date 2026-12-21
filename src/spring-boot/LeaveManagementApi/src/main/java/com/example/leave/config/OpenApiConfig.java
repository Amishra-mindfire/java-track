package com.example.leave.config;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

import com.example.leave.security.AuthenticatedUser;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * The OpenAPI description behind Swagger UI ({@code /swagger-ui.html}) and {@code /v3/api-docs}.
 * <p>
 * Endpoints describe themselves with annotations in the controllers. This class adds what they share:
 * the general description, the login scheme, and the errors every endpoint can return.
 */
@Configuration
public class OpenApiConfig {

    /** Name of the login scheme, used by the "Authorize" button. */
    public static final String BEARER = "bearerAuth";

    private static final String PROBLEM_JSON = "application/problem+json";

    static {
        // Filled in from the token, never sent by the client, so it must not appear as an input.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(AuthenticatedUser.class);
    }

    /**
     * @return the description shown at the top of Swagger UI, and the login scheme every endpoint needs
     */
    @Bean
    public OpenAPI leaveManagementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Leave Management API")
                        .version("1.0")
                        .description("""
                                Employees apply for leave; their manager or an administrator approves or rejects it. \
                                Approved days are taken from yearly balances per leave type.

                                **To try it:** run *POST /api/auth/login*, copy the `accessToken`, click \
                                **Authorize** and paste it. The first administrator comes from the `ADMIN_EMAIL` and \
                                `ADMIN_PASSWORD` environment variables.

                                **Roles:** EMPLOYEE works with their own data; MANAGER also sees and decides on their \
                                direct reports; ADMIN manages everyone.

                                **Errors** use RFC 9457 problem details: `title`, `status`, `detail`, and `errors` with \
                                one message per field when validation fails."""))
                .components(new Components()
                        .addSecuritySchemes(BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("The accessToken returned by POST /api/auth/login"))
                        .addSchemas("ProblemDetail", problemSchema()))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /**
     * Adds the errors that any endpoint can return, so they are not repeated on every method, and shows all
     * errors in the problem format. Errors that only some endpoints return, such as 404 or 409, are declared
     * on those endpoints.
     *
     * @return adds the shared error responses to every operation
     */
    @Bean
    public OperationCustomizer commonErrors() {
        return (operation, handlerMethod) -> {
            ApiResponses responses = operation.getResponses();
            // Errors declared on an endpoint would otherwise be shown with the format of its success response.
            responses.forEach((code, response) -> {
                if (code.startsWith("4") || code.startsWith("5")) {
                    response.setContent(problemContent());
                }
            });
            boolean open = operation.getSecurity() != null && operation.getSecurity().isEmpty();
            responses.putIfAbsent("400", problem("Malformed or invalid input; `errors` lists the invalid fields"));
            if (!open) {
                responses.putIfAbsent("401", problem("No token, or an invalid or expired one"));
                responses.putIfAbsent("403", problem("The role or the data does not allow this"));
            }
            responses.putIfAbsent("500", problem("Unexpected error; the details are only in the log"));
            return operation;
        };
    }

    private static ApiResponse problem(String description) {
        return new ApiResponse().description(description).content(problemContent());
    }

    private static Content problemContent() {
        return new Content().addMediaType(PROBLEM_JSON,
                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail")));
    }

    @SuppressWarnings("rawtypes")
    private static Schema problemSchema() {
        return ModelConverters.getInstance().readAllAsResolvedSchema(ProblemDetail.class).schema;
    }
}
