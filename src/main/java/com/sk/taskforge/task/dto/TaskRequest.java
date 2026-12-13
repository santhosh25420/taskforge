package com.sk.taskforge.task.dto;

import com.sk.taskforge.task.domain.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record TaskRequest(
        @NotNull UUID projectId,
        @NotBlank @Size(max = 320) String title,
        String description,
        TaskStatus status
) {
}
