package com.sk.taskforge.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ProjectRequest(
        @NotNull UUID organisationId,
        @NotBlank @Size(max = 320) String title
) {
}
