package com.sk.taskforge.organisation.dto;

import lombok.Builder;
import java.util.UUID;

@Builder
public record OrganisationResponseDto(UUID id, String name, UUID ownerId, String owner) {

}
