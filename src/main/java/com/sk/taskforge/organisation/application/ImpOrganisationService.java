package com.sk.taskforge.organisation.application;

import com.sk.taskforge.common.exception.EmptyDataException;
import com.sk.taskforge.common.exception.ResourceNotFoundException;
import com.sk.taskforge.organisation.domain.Organisation;
import com.sk.taskforge.organisation.domain.OrganisationMembers;
import com.sk.taskforge.organisation.dto.OrganisationRequestDto;
import com.sk.taskforge.organisation.dto.OrganisationResponseDto;
import com.sk.taskforge.organisation.exception.InvalidOrgNameException;
import com.sk.taskforge.organisation.mapper.OrganisationMapper;
import com.sk.taskforge.organisation.persistence.IOrganisationMemberRepository;
import com.sk.taskforge.organisation.persistence.IOrganisationRepository;
import com.sk.taskforge.user.application.IUsersServices;
import com.sk.taskforge.user.domain.Users;
import com.sk.taskforge.user.exception.UserNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
public class ImpOrganisationService implements IOrganisationService{

    private final IOrganisationRepository orgRepo;
    private final IOrganisationMemberRepository organisationMemberRepository;
    private final OrganisationMapper mapper;
    private final IUsersServices usersServices;

    public ImpOrganisationService(IOrganisationRepository repository,
                                  IOrganisationMemberRepository organisationMemberRepository,
                                  OrganisationMapper mapper,
                                  IUsersServices usersServices){
        this.orgRepo = repository;
        this.organisationMemberRepository = organisationMemberRepository;
        this.mapper = mapper;
        this.usersServices = usersServices;
    }

    @Override
    @Transactional
    public OrganisationResponseDto addOrganisation(OrganisationRequestDto organisationRequestDto) {
        if(Objects.isNull(organisationRequestDto)){
            log.warn("Organisation Request Data is empty");
            throw new EmptyDataException("Organisation Details cannot be null pr empty");
        }
        Users owner;
        try {
            owner = usersServices.getUsersEntityById(organisationRequestDto.getOwnerId());
        } catch (UserNotFoundException ex) {
            throw new UserNotFoundException("Owner doesn't exist with id: " + organisationRequestDto.getOwnerId());
        }

        Organisation organisation = save(mapper.toEntity(organisationRequestDto, owner));
        OrganisationMembers membership = OrganisationMembers.builder()
                .organisation(organisation)
                .user(owner)
                .name(owner.getName())
                .role("OWNER")
                .build();
        organisationMemberRepository.save(membership);
        return mapper.toResponse(organisation);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrganisationResponseDto> findAll() {
        return orgRepo.findAll().stream().map(mapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public OrganisationResponseDto findById(UUID id) {
        return mapper.toResponse(find(id));
    }

    @Override
    @Transactional
    public OrganisationResponseDto rename(UUID id, String name) {
        Organisation organisation = find(id);
        organisation.setName(name);
        return mapper.toResponse(save(organisation));
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Organisation organisation = find(id);
        organisationMemberRepository.deleteForOrganisation(id);
        orgRepo.delete(organisation);
    }

    private Organisation save(Organisation organisation) {
        try {
            return orgRepo.saveAndFlush(organisation);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException violation
                    && "uk_organisation_name_owner_id".equalsIgnoreCase(violation.getConstraintName())) {
                throw new InvalidOrgNameException("Organisation with name : " + organisation.getName() + " already exists");
            }
            throw ex;
        }
    }

    private Organisation find(UUID id) {
        return orgRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Organisation", id));
    }
}
