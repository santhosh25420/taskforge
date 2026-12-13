package com.sk.taskforge.organisation.application;

import com.sk.taskforge.organisation.dto.OrganisationRequestDto;
import com.sk.taskforge.organisation.dto.OrganisationResponseDto;

import java.util.List;
import java.util.UUID;

public interface IOrganisationService {

    OrganisationResponseDto addOrganisation(OrganisationRequestDto organisationRequestDto);

    List<OrganisationResponseDto> findAll();

    OrganisationResponseDto findById(UUID id);

    OrganisationResponseDto rename(UUID id, String name);

    void delete(UUID id);
}
