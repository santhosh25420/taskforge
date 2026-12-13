package com.sk.taskforge.task.application;

import com.sk.taskforge.common.exception.ResourceNotFoundException;
import com.sk.taskforge.project.domain.Projects;
import com.sk.taskforge.project.persistence.ProjectRepository;
import com.sk.taskforge.task.domain.Task;
import com.sk.taskforge.task.domain.TaskStatus;
import com.sk.taskforge.task.dto.TaskRequest;
import com.sk.taskforge.task.dto.TaskResponse;
import com.sk.taskforge.task.persistence.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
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
class TaskServiceTest {

    @Mock TaskRepository tasks;
    @Mock ProjectRepository projects;
    @InjectMocks TaskService service;

    private final Projects project = Projects.builder().id(UUID.randomUUID()).build();
    private final UUID id = UUID.randomUUID();
    private final Task task = new Task();
    private final TaskResponse expected = new TaskResponse(id, project.getId(), "Review", "Review copy", TaskStatus.DONE);

    @BeforeEach
    void setUpTask() {
        task.setId(id);
        task.setProject(project);
        task.setTitle("Review");
        task.setDescription("Review copy");
        task.setStatus(TaskStatus.DONE);
    }

    @Test
    void createDefaultsToTodoAndReturnsTheSavedId() {
        when(projects.findById(project.getId())).thenReturn(Optional.of(project));
        when(tasks.save(any(Task.class))).thenAnswer(invocation -> {
            Task saved = invocation.getArgument(0);
            saved.setId(id);
            return saved;
        });

        assertThat(service.create(new TaskRequest(project.getId(), "Draft", null, null)))
                .isEqualTo(new TaskResponse(id, project.getId(), "Draft", null, TaskStatus.TODO));
    }

    @Test
    void createRejectsMissingProjectBeforeSavingTask() {
        assertThatThrownBy(() -> service.create(new TaskRequest(project.getId(), "Draft", null, null)))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Project not found with id: " + project.getId());
        verifyNoInteractions(tasks);
    }

    @Test
    void getReturnsStoredTaskDetails() {
        when(tasks.findById(id)).thenReturn(Optional.of(task));
        assertThat(service.get(id)).isEqualTo(expected);
    }

    @Test
    void listUsesTheProjectFilterWhenSupplied() {
        UUID otherProject = UUID.randomUUID();
        when(tasks.findAll()).thenReturn(List.of(task));
        when(tasks.findByProject_Id(project.getId())).thenReturn(List.of(task));

        assertThat(service.list(null)).containsExactly(expected);
        assertThat(service.list(project.getId())).containsExactly(expected);
        assertThat(service.list(otherProject)).isEmpty();
        verify(tasks).findByProject_Id(otherProject);
    }

    @Test
    void updateReplacesDetailsAndMovesTaskToAnotherProject() {
        Projects destination = Projects.builder().id(UUID.randomUUID()).build();
        when(tasks.findById(id)).thenReturn(Optional.of(task));
        when(projects.findById(destination.getId())).thenReturn(Optional.of(destination));

        TaskRequest request = new TaskRequest(destination.getId(), "Rewrite", "New copy", TaskStatus.IN_PROGRESS);
        assertThat(service.update(id, request))
                .isEqualTo(new TaskResponse(id, destination.getId(), "Rewrite", "New copy", TaskStatus.IN_PROGRESS));
        assertThat(task.getProject()).isSameAs(destination);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void fullReplacementClearsOmittedDescriptionAndResetsStatus() {
        when(tasks.findById(id)).thenReturn(Optional.of(task));
        when(projects.findById(project.getId())).thenReturn(Optional.of(project));

        assertThat(service.update(id, new TaskRequest(project.getId(), "Restart", null, null)))
                .isEqualTo(new TaskResponse(id, project.getId(), "Restart", null, TaskStatus.TODO));
        assertThat(task.getDescription()).isNull();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    void missingDestinationLeavesExistingTaskIntact() {
        UUID missing = UUID.randomUUID();
        when(tasks.findById(id)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.update(id, new TaskRequest(missing, "Changed", null, null)))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Project not found with id: " + missing);
        assertThat(TaskResponse.from(task)).isEqualTo(expected);
    }

    @Test
    void deleteRemovesTheRequestedTask() {
        when(tasks.findById(id)).thenReturn(Optional.of(task));
        service.delete(id);
        verify(tasks).delete(task);
    }

    @Test
    void missingTaskCannotBeReadUpdatedOrDeleted() {
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Task not found with id: " + id);
        assertThatThrownBy(() -> service.update(id, new TaskRequest(project.getId(), "Changed", null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(id)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(projects);
        verify(tasks, never()).delete(any());
    }
}
