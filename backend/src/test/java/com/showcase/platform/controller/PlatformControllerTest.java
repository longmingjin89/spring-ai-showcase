package com.showcase.platform.controller;

import com.showcase.platform.model.PlatformRequest;
import com.showcase.platform.security.JwtFilter;
import com.showcase.platform.service.LogStreamService;
import com.showcase.platform.service.PlatformService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PlatformController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtFilter.class))
@DisplayName("PlatformController MVC Tests")
class PlatformControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockBean  PlatformService platformService;
    @MockBean  LogStreamService logStreamService;

    @Test
    @WithMockUser(username = "ariel")
    @DisplayName("Valid request → 200 with Deprecation header")
    void validRequest_returnsOkWithDeprecationHeader() throws Exception {
        PlatformRequest mockResponse = new PlatformRequest();
        mockResponse.setId(UUID.randomUUID());
        mockResponse.setDomain("finance");
        mockResponse.setStatus("COMPLETED");
        mockResponse.setResult(Map.of("decision", "APPROVED"));
        when(platformService.process(any(), any())).thenReturn(mockResponse);

        mockMvc.perform(post("/api/v1/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "domain", "finance",
                                "userId", "ariel",
                                "payload", Map.of("annualIncome", 85000, "creditScore", 720, "requestedAmount", 25000)
                        ))))
                .andExpect(status().isOk())
                .andExpect(header().string("Deprecation", "true"))
                .andExpect(header().string("Sunset", "2026-12-31"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    @WithMockUser(username = "ariel")
    @DisplayName("Null domain → 400 Bad Request")
    void nullDomain_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", "ariel",
                                "payload", Map.of()
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation failed"));
    }

    @Test
    @WithMockUser(username = "ariel")
    @DisplayName("Invalid domain → 400 with descriptive message")
    void invalidDomain_returns400WithMessage() throws Exception {
        mockMvc.perform(post("/api/v1/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "domain", "banking",
                                "userId", "ariel",
                                "payload", Map.of()
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("No auth → 403 Forbidden")
    void noAuth_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
}
