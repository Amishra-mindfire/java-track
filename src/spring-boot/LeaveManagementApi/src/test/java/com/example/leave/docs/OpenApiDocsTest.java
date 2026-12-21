package com.example.leave.docs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.jayway.jsonpath.JsonPath;

/**
 * Tests the OpenAPI description: open without a token, complete, and accurate about security.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiDocsTest {

    @Autowired
    private MockMvc mvc;

    /** Spring's table of every endpoint the application really serves. */
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private String docs;

    @BeforeEach
    void loadTheDocs() throws Exception {
        docs = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void everyEndpointIsDocumented() {
        Set<String> served = new HashSet<>();
        mappings.getHandlerMethods().forEach((info, method) -> info.getPatternValues().stream()
                .filter(path -> path.startsWith("/api/"))
                .forEach(path -> info.getMethodsCondition().getMethods()
                        .forEach(http -> served.add(http.name() + " " + path))));
        Set<String> documented = new HashSet<>();
        Map<String, Map<String, Object>> paths = JsonPath.read(docs, "$.paths");
        paths.forEach((path, operations) -> operations.keySet()
                .forEach(http -> documented.add(http.toUpperCase() + " " + path)));

        assertThat(served).hasSize(19);
        assertThat(documented).isEqualTo(served);
    }

    @Test
    void everyOperationHasASummaryAndATag() {
        List<Object> withoutSummary = JsonPath.read(docs, "$.paths.*.*[?(!@.summary)]");
        List<Object> withoutTag = JsonPath.read(docs, "$.paths.*.*[?(!@.tags)]");

        assertThat(withoutSummary).isEmpty();
        assertThat(withoutTag).isEmpty();
    }

    @Test
    void loginIsOpenAndEverythingElseNeedsTheToken() {
        assertThat(JsonPath.<String>read(docs, "$.components.securitySchemes.bearerAuth.scheme")).isEqualTo("bearer");
        assertThat(JsonPath.<List<Object>>read(docs, "$.security[*].bearerAuth")).hasSize(1);
        assertThat(JsonPath.<List<Object>>read(docs, "$.paths['/api/auth/login'].post.security")).isEmpty();
        assertThat(JsonPath.<Map<String, Object>>read(docs, "$.paths['/api/auth/login'].post.responses"))
                .containsKeys("200", "400", "401").doesNotContainKey("403");
    }

    @Test
    void errorsAreDocumentedWithTheProblemFormat() {
        assertThat(JsonPath.<Map<String, Object>>read(docs, "$.paths['/api/leave-requests/{id}/approve'].post.responses"))
                .containsKeys("200", "400", "401", "403", "404", "409", "500");
        assertThat(JsonPath.<String>read(docs,
                "$.paths['/api/employees/{id}'].get.responses['404'].content['application/problem+json'].schema.$ref"))
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(JsonPath.<Map<String, Object>>read(docs, "$.paths['/api/employees'].post.responses"))
                .containsKeys("201", "409", "422");
        assertThat(JsonPath.<String>read(docs,
                "$.paths['/api/leave-requests/{id}/approve'].post.responses['409'].content['application/problem+json'].schema.$ref"))
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(JsonPath.<List<String>>read(docs,
                "$.paths['/api/leave-requests/{id}/approve'].post.responses['200'].content.*.schema.$ref"))
                .containsOnly("#/components/schemas/LeaveRequestResponse");
    }

    @Test
    void theLoggedInUserIsNotShownAsAnInput() {
        assertThat(docs).doesNotContain("AuthenticatedUser");
        List<Object> userParameters = JsonPath.read(docs, "$.paths.*.*.parameters[?(@.name == 'user')]");
        assertThat(userParameters).isEmpty();
    }

    @Test
    void swaggerUiIsOpenWithoutAToken() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
