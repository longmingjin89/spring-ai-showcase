package com.showcase.platform.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.Map;

@Data
public class PlatformRequestDto {

    @NotBlank(message = "domain is required")
    @Pattern(regexp = "^(finance|commerce|health|logistics)$",
             message = "domain must be one of: finance, commerce, health, logistics")
    private String domain;

    @NotBlank(message = "userId is required")
    private String userId;

    @NotNull(message = "payload is required")
    private Map<String, Object> payload;
}
