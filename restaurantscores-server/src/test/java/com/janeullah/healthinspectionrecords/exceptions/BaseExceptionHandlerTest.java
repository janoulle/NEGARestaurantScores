package com.janeullah.healthinspectionrecords.exceptions;

import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

public class BaseExceptionHandlerTest {
    private MockMvc mockMvc;

    @Before
    public void setup() {
        mockMvc = standaloneSetup(new FakeController())
                .setControllerAdvice(new BaseExceptionHandler()).build();
    }

    @Test
    public void unexpectedErrorNeverReturnsExceptionDetails() throws Exception {
        mockMvc.perform(get("/fakeController/testError"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code", is("INTERNAL_SERVER_ERROR")))
                .andExpect(jsonPath("$.message", is("Request could not be completed")))
                .andExpect(jsonPath("$.throwable").doesNotExist())
                .andExpect(content().string(not(containsString("synthetic-provider-detail"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("stackTrace"))));
    }

    @Test
    public void unsupportedMethodKeepsStatusAndAllowedMethods() throws Exception {
        mockMvc.perform(post("/fakeController/testError"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.code", is("METHOD_NOT_ALLOWED")))
                .andExpect(jsonPath("$.throwable").doesNotExist());
    }

    @Test
    public void invalidInputKeepsBadRequestWithoutEchoingSubmittedValue() throws Exception {
        mockMvc.perform(get("/fakeController/requiresValue").param("value", "synthetic-private-input"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("BAD_REQUEST")))
                .andExpect(jsonPath("$.throwable").doesNotExist())
                .andExpect(content().string(not(containsString("synthetic-private-input"))));
    }

    @Controller
    private static class FakeController {
        @GetMapping("/fakeController/testError")
        public String simulateException() {
            throw new IllegalStateException("synthetic-provider-detail");
        }

        @GetMapping("/fakeController/requiresValue")
        @ResponseBody
        public Integer requiresValue(@RequestParam("value") Integer value) {
            return value;
        }
    }
}
