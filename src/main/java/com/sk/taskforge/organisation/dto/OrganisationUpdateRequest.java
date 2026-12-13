package com.sk.taskforge.organisation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganisationUpdateRequest(@NotBlank @Size(max = 255) String name) {
}
