package com.sk.taskforge.project.dto;

import com.sk.taskforge.project.domain.Projects;

import java.util.UUID;

public record ProjectResponse(UUID id, UUID organisationId, String title) {
    public static ProjectResponse from(Projects project) {
        return new ProjectResponse(project.getId(), project.getOrganisation().getId(), project.getTitle());
    }
}
