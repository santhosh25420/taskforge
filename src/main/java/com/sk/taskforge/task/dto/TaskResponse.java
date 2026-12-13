package com.sk.taskforge.task.dto;

import com.sk.taskforge.task.domain.Task;
import com.sk.taskforge.task.domain.TaskStatus;

import java.util.UUID;

public record TaskResponse(UUID id, UUID projectId, String title, String description, TaskStatus status) {
    public static TaskResponse from(Task task) {
        return new TaskResponse(task.getId(), task.getProject().getId(), task.getTitle(),
                task.getDescription(), task.getStatus());
    }
}
