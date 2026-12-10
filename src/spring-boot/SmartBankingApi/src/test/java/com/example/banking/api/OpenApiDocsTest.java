package com.example.banking.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checks the generated OpenAPI documentation: it is public, lists every endpoint, describes the
 * JWT scheme, marks only register and login as public, and hides the server-side {@code Caller}
 * parameter.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiDocsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void apiDocsArePublicAndDescribeTheEndpointsAndTheJwtScheme() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Smart Banking API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/accounts/{accountNumber}/initial-deposit'].post").exists())
                .andExpect(jsonPath("$.paths['/api/transfers'].post").exists())
                .andExpect(jsonPath("$.paths['/api/customers/me'].get").exists());
    }

    @Test
    void onlyRegisterAndLoginArePublic() throws Exception {
        // An empty "security" list on an operation overrides the global JWT requirement.
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/transfers'].post.security").doesNotExist());
    }

    @Test
    void callerIsNotDocumentedAsAParameter() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/accounts'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/accounts/{accountNumber}'].get.parameters[*].name",
                        not(empty())))
                .andExpect(content().string(not(containsString("\"caller\""))));
    }

    @Test
    void swaggerUiIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("swagger-ui")));
    }
}
