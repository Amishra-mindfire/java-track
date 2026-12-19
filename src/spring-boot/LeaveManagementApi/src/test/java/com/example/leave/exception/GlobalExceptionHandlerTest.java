package com.example.leave.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import java.time.LocalDate;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Tests the error responses of {@link GlobalExceptionHandler} through MockMvc, using a small
 * controller that fails on request. {@code @WebMvcTest} starts only the web layer, without a database.
 */
@WebMvcTest(GlobalExceptionHandlerTest.FailingController.class)
// Security filters are left out: this test is about error responses, not about access.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandlerTest.FailingController.class)
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private static final String SECRET = "asha@example.com";

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest(name = "{0} is answered with {1}")
    @CsvSource(delimiter = '|', textBlock = """
            not-found  | 404 | Not found               | Employee 7 does not exist.
            duplicate  | 409 | Already exists          | This email is already in use.
            rule       | 422 | Not allowed             | You cannot approve your own leave.
            concurrent | 409 | Changed by someone else | The data was changed at the same time. Load it again and retry.
            """)
    void mapsExceptionsToStatusTitleAndDetail(String failure, int status, String title, String detail)
            throws Exception {
        mvc.perform(get("/test/fail/{failure}", failure))
                .andExpect(status().is(status))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.instance").value("/test/fail/" + failure))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void databaseConstraintIsA409ThatRevealsNoData(CapturedOutput output) throws Exception {
        mvc.perform(get("/test/fail/constraint"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The change conflicts with existing data."))
                .andExpect(content().string(not(containsString(SECRET))));

        assertThat(output).contains("uk_employees_email").doesNotContain(SECRET);
    }

    @Test
    void unexpectedErrorIsLoggedButNotShownToTheClient(CapturedOutput output) throws Exception {
        mvc.perform(get("/test/fail/bug"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Internal error"))
                .andExpect(content().string(not(containsString("internal detail"))));

        assertThat(output).contains("ERROR").contains("IllegalStateException: internal detail");
    }

    @Test
    void invalidBodyListsEveryFieldWithoutLoggingItsValue(CapturedOutput output) throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": " ", "date": null, "note": "%s"}""".formatted(SECRET)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").value("Name is required"))
                .andExpect(jsonPath("$.errors.date").value("Date is required"));

        assertThat(output).contains("Invalid fields: [date, name]").doesNotContain(SECRET);
    }

    @Test
    void invalidQueryParameterUsesTheSameFormat() throws Exception {
        mvc.perform(get("/test/page").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.size").value("Size must be at least 1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{not json", "{\"name\": \"Asha\", \"date\": \"31/03/2027\"}"})
    void unreadableBodyIsA400(String body) throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void parameterOfTheWrongTypeIsA400ThatNamesTheParameter() throws Exception {
        mvc.perform(get("/test/page").param("size", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Parameter 'size' has an invalid value."));
    }

    @Test
    void springsOwnErrorsUseTheSameFormat() throws Exception {
        mvc.perform(get("/nothing/here"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("There is nothing at this address."))
                .andExpect(jsonPath("$.timestamp").exists());
        mvc.perform(put("/test/body"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    /** Exists only in this test: each address fails in a different way. */
    @RestController
    static class FailingController {

        @GetMapping("/test/fail/{failure}")
        void fail(@PathVariable String failure) {
            throw switch (failure) {
                case "not-found" -> new ResourceNotFoundException("Employee", 7L);
                case "duplicate" -> new DuplicateResourceException("This email is already in use.");
                case "rule" -> new BusinessRuleException("You cannot approve your own leave.");
                case "concurrent" -> new ObjectOptimisticLockingFailureException("Employee", 7L);
                case "constraint" -> new DataIntegrityViolationException("Duplicate entry " + SECRET,
                        new ConstraintViolationException("Duplicate entry " + SECRET, new SQLException(),
                                "uk_employees_email"));
                default -> new IllegalStateException("internal detail");
            };
        }

        @PostMapping("/test/body")
        void body(@Valid @RequestBody Body body) {
        }

        @GetMapping("/test/page")
        void page(@RequestParam @Min(value = 1, message = "Size must be at least 1") int size) {
        }
    }

    record Body(@NotBlank(message = "Name is required") String name,
                @NotNull(message = "Date is required") LocalDate date,
                String note) {
    }
}
