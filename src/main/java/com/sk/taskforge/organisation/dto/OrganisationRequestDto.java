package com.sk.taskforge.organisation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class OrganisationRequestDto {

    @NotBlank(message = "Organisation name can\'t be null")
    @Size(max = 255)
    private String name;

    @NotNull(message = "Organisation owner can\'t be null")
    private UUID ownerId;
}
