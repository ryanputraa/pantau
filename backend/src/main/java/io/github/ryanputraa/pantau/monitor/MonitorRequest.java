package io.github.ryanputraa.pantau.monitor;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the admin API takes to create or replace a monitor. Unset numbers fall back to the defaults. */
public record MonitorRequest(
        @NotBlank @Size(max = 120) String name,
        @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "use lowercase letters, digits and dashes")
                @Size(max = 80)
                String slug,
        @NotNull MonitorType type,
        @NotBlank @Size(max = 2048) String target,
        @Min(10) @Max(86_400) Integer intervalSeconds,
        @Min(100) @Max(60_000) Integer timeoutMs,
        @Size(max = 32) String expectedStatus,
        @Size(max = 255) String keyword,
        @Min(1) @Max(10) Integer failureThreshold,
        Boolean publicVisible,
        Boolean enabled) {}
