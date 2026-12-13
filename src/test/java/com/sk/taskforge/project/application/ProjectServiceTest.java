package com.sk.taskforge.project.application;

import com.sk.taskforge.common.exception.ResourceNotFoundException;
import com.sk.taskforge.organisation.domain.Organisation;
import com.sk.taskforge.organisation.persistence.IOrganisationRepository;
import com.sk.taskforge.project.domain.Projects;
import com.sk.taskforge.project.dto.ProjectRequest;
import com.sk.taskforge.project.dto.ProjectResponse;
import com.sk.taskforge.project.persistence.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock ProjectRepository projects;
    @Mock IOrganisationRepository organisations;
    @InjectMocks ProjectService service;

    private final Organisation organisation = Organisation.builder().id(UUID.randomUUID()).build();
    private final UUID id = UUID.randomUUID();
    private final Projects project = Projects.builder().id(id).organisation(organisation).title("API").build();
    private final ProjectResponse expected = new ProjectResponse(id, organisation.getId(), "API");

    @Test
    void createReturnsSavedIdAndRequestedOrganisation() {
        when(organisations.findById(organisation.getId())).thenReturn(Optional.of(organisation));
        when(projects.save(any(Projects.class))).thenAnswer(invocation -> {
            Projects saved = invocation.getArgument(0);
            saved.setId(id);
            return saved;
        });

        assertThat(service.create(new ProjectRequest(organisation.getId(), "API"))).isEqualTo(expected);
    }

    @Test
    void cannotCreateProjectWithoutAnExistingOrganisation() {
        assertThatThrownBy(() -> service.create(new ProjectRequest(organisation.getId(), "API")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Organisation not found with id: " + organisation.getId());
        verifyNoInteractions(projects);
    }

    @Test
    void getReturnsProjectWithItsParentId() {
        when(projects.findById(id)).thenReturn(Optional.of(project));
        assertThat(service.get(id)).isEqualTo(expected);
    }

    @Test
    void listIncludesProjectsFromDifferentOrganisationsOrFiltersByParent() {
        Organisation other = Organisation.builder().id(UUID.randomUUID()).build();
        Projects website = Projects.builder().id(UUID.randomUUID()).organisation(other).title("Website").build();
        when(projects.findAll()).thenReturn(List.of(project, website));
        when(projects.findByOrganisation_Id(organisation.getId())).thenReturn(List.of(project));

        assertThat(service.list(null)).containsExactlyInAnyOrder(expected,
                new ProjectResponse(website.getId(), other.getId(), "Website"));
        assertThat(service.list(organisation.getId())).containsExactly(expected);
    }

    @Test
    void updateCanRenameAndMoveTheSameProject() {
        Organisation destination = Organisation.builder().id(UUID.randomUUID()).build();
        when(projects.findById(id)).thenReturn(Optional.of(project));
        when(organisations.findById(destination.getId())).thenReturn(Optional.of(destination));

        assertThat(service.update(id, new ProjectRequest(destination.getId(), "Platform")))
                .isEqualTo(new ProjectResponse(id, destination.getId(), "Platform"));
        assertThat(project.getOrganisation()).isSameAs(destination);
        assertThat(project.getTitle()).isEqualTo("Platform");
    }

    @Test
    void updateRejectsMissingDestinationBeforeChangingProject() {
        UUID missing = UUID.randomUUID();
        when(projects.findById(id)).thenReturn(Optional.of(project));

        assertThatThrownBy(() -> service.update(id, new ProjectRequest(missing, "Changed")))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Organisation not found with id: " + missing);
        assertThat(project.getOrganisation()).isSameAs(organisation);
        assertThat(project.getTitle()).isEqualTo("API");
    }

    @Test
    void deleteRemovesTheRequestedProject() {
        when(projects.findById(id)).thenReturn(Optional.of(project));
        service.delete(id);
        verify(projects).delete(project);
    }

    @Test
    void missingProjectCannotBeReadUpdatedOrDeleted() {
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Project not found with id: " + id);
        assertThatThrownBy(() -> service.update(id, new ProjectRequest(organisation.getId(), "Changed")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(id)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(organisations);
        verify(projects, never()).delete(any());
    }
}
