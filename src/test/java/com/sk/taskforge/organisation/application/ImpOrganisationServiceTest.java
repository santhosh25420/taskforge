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
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ImpOrganisationServiceTest {

    @Mock
    private IOrganisationRepository organisationRepository;

    @Mock
    private IOrganisationMemberRepository organisationMemberRepository;

    @Mock
    private OrganisationMapper organisationMapper;

    @Mock
    private IUsersServices usersServices;

    @InjectMocks
    private ImpOrganisationService organisationService;

    @Test
    void addOrganisationShouldRejectNullRequest() {
        assertThatThrownBy(() -> organisationService.addOrganisation(null))
                .isInstanceOf(EmptyDataException.class)
                .hasMessage("Organisation Details cannot be null pr empty");

        verifyNoInteractions(organisationRepository, organisationMemberRepository,
                organisationMapper, usersServices);
    }

    @Test
    void addOrganisationShouldPersistOrganisationAndOwnerMembership() {
        UUID ownerId = UUID.randomUUID();
        Users owner = Users.builder().id(ownerId).name("Sahil Kumar").build();
        OrganisationRequestDto request = OrganisationRequestDto.builder()
                .name("TaskForge").ownerId(ownerId).build();
        Organisation organisation = Organisation.builder().name("TaskForge").owner(owner).build();
        OrganisationResponseDto expected = OrganisationResponseDto.builder()
                .name("TaskForge").owner("Sahil Kumar").build();

        when(usersServices.getUsersEntityById(ownerId)).thenReturn(owner);
        when(organisationMapper.toEntity(request, owner)).thenReturn(organisation);
        when(organisationRepository.saveAndFlush(organisation)).thenReturn(organisation);
        when(organisationMapper.toResponse(organisation)).thenReturn(expected);

        OrganisationResponseDto result = organisationService.addOrganisation(request);

        assertThat(result).isEqualTo(expected);
        verify(organisationRepository).saveAndFlush(organisation);
        ArgumentCaptor<OrganisationMembers> memberCaptor = ArgumentCaptor.forClass(OrganisationMembers.class);
        verify(organisationMemberRepository).save(memberCaptor.capture());
        OrganisationMembers ownerMember = memberCaptor.getValue();
        assertThat(ownerMember.getOrganisation()).isSameAs(organisation);
        assertThat(ownerMember.getUser()).isSameAs(owner);
        assertThat(ownerMember.getName()).isEqualTo("Sahil Kumar");
        assertThat(ownerMember.getRole()).isEqualTo("OWNER");
    }

    @Test
    void addOrganisationShouldRejectMissingOwner() {
        UUID ownerId = UUID.randomUUID();
        OrganisationRequestDto request = OrganisationRequestDto.builder()
                .name("TaskForge").ownerId(ownerId).build();
        when(usersServices.getUsersEntityById(ownerId))
                .thenThrow(new UserNotFoundException("missing"));

        assertThatThrownBy(() -> organisationService.addOrganisation(request))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessage("Owner doesn't exist with id: " + ownerId);
        verifyNoInteractions(organisationRepository, organisationMemberRepository, organisationMapper);
    }

    @Test
    void addOrganisationShouldTranslateDuplicateNameFailure() {
        UUID ownerId = UUID.randomUUID();
        Users owner = Users.builder().id(ownerId).name("Sahil Kumar").build();
        OrganisationRequestDto request = OrganisationRequestDto.builder()
                .name("TaskForge").ownerId(ownerId).build();
        Organisation organisation = Organisation.builder().name("TaskForge").owner(owner).build();
        when(usersServices.getUsersEntityById(ownerId)).thenReturn(owner);
        when(organisationMapper.toEntity(request, owner)).thenReturn(organisation);
        when(organisationRepository.saveAndFlush(organisation))
                .thenThrow(new DataIntegrityViolationException("duplicate",
                        new ConstraintViolationException("duplicate", new SQLException(), "uk_organisation_name_owner_id")));

        assertThatThrownBy(() -> organisationService.addOrganisation(request))
                .isInstanceOf(InvalidOrgNameException.class)
                .hasMessage("Organisation with name : TaskForge already exists");
        verify(organisationMemberRepository, never()).save(any());
    }

    @Test
    void listReturnsOrganisationsWithTheirOwnerDetails() {
        Users owner = Users.builder().id(UUID.randomUUID()).name("Alex").build();
        Organisation organisation = Organisation.builder().id(UUID.randomUUID()).name("Team").owner(owner).build();
        when(organisationRepository.findAll()).thenReturn(List.of(organisation));
        when(organisationMapper.toResponse(organisation)).thenCallRealMethod();

        assertThat(organisationService.findAll()).containsExactly(
                new OrganisationResponseDto(organisation.getId(), "Team", owner.getId(), "Alex"));
    }

    @Test
    void getReturnsTheOrganisationWithTheRequestedId() {
        Users owner = Users.builder().id(UUID.randomUUID()).name("Alex").build();
        Organisation organisation = Organisation.builder().id(UUID.randomUUID()).name("Team").owner(owner).build();
        when(organisationRepository.findById(organisation.getId())).thenReturn(Optional.of(organisation));
        when(organisationMapper.toResponse(organisation)).thenCallRealMethod();

        assertThat(organisationService.findById(organisation.getId())).isEqualTo(
                new OrganisationResponseDto(organisation.getId(), "Team", owner.getId(), "Alex"));
    }

    @Test
    void renameChangesTheNameAndPreservesOwnerAndMemberships() {
        Users owner = Users.builder().id(UUID.randomUUID()).name("Alex").build();
        Organisation organisation = Organisation.builder().id(UUID.randomUUID()).name("Team").owner(owner).build();
        when(organisationRepository.findById(organisation.getId())).thenReturn(Optional.of(organisation));
        when(organisationRepository.saveAndFlush(organisation)).thenReturn(organisation);
        when(organisationMapper.toResponse(organisation)).thenCallRealMethod();

        assertThat(organisationService.rename(organisation.getId(), "Engineering")).isEqualTo(
                new OrganisationResponseDto(organisation.getId(), "Engineering", owner.getId(), "Alex"));
        verifyNoInteractions(usersServices, organisationMemberRepository);
    }

    @Test
    void renamePropagatesUnrelatedDatabaseFailures() {
        UUID id = UUID.randomUUID();
        Organisation organisation = Organisation.builder().id(id).name("Team").build();
        var failure = new DataIntegrityViolationException("foreign key",
                new ConstraintViolationException("foreign key", new SQLException(), "fk_organisations_owner"));
        when(organisationRepository.findById(id)).thenReturn(Optional.of(organisation));
        when(organisationRepository.saveAndFlush(organisation)).thenThrow(failure);

        assertThatThrownBy(() -> organisationService.rename(id, "New name")).isSameAs(failure);
    }

    @Test
    void deleteRemovesMembershipsBeforeTheOrganisation() {
        UUID id = UUID.randomUUID();
        Organisation organisation = Organisation.builder().id(id).build();
        when(organisationRepository.findById(id)).thenReturn(Optional.of(organisation));

        organisationService.delete(id);

        var order = inOrder(organisationMemberRepository, organisationRepository);
        order.verify(organisationMemberRepository).deleteForOrganisation(id);
        order.verify(organisationRepository).delete(organisation);
        verifyNoInteractions(usersServices);
    }

    @Test
    void missingOrganisationCannotBeReadRenamedOrDeleted() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> organisationService.findById(id)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Organisation not found with id: " + id);
        assertThatThrownBy(() -> organisationService.rename(id, "New name")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> organisationService.delete(id)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(organisationMemberRepository);
        verify(organisationRepository, never()).delete(any());
    }
}
