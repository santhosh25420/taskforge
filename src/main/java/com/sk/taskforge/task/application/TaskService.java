package com.sk.taskforge.task.application;

import com.sk.taskforge.common.exception.ResourceNotFoundException;
import com.sk.taskforge.project.persistence.ProjectRepository;
import com.sk.taskforge.task.domain.Task;
import com.sk.taskforge.task.domain.TaskStatus;
import com.sk.taskforge.task.dto.TaskRequest;
import com.sk.taskforge.task.dto.TaskResponse;
import com.sk.taskforge.task.persistence.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskService {

    private final TaskRepository repository;
    private final ProjectRepository projectRepository;

    public List<TaskResponse> list(UUID projectId) {
        List<Task> tasks = projectId == null ? repository.findAll() : repository.findByProject_Id(projectId);
        return tasks.stream().map(TaskResponse::from).toList();
    }

    public TaskResponse get(UUID id) {
        return TaskResponse.from(find(id));
    }

    @Transactional
    public TaskResponse create(TaskRequest request) {
        Task task = new Task();
        apply(task, request);
        return TaskResponse.from(repository.save(task));
    }

    @Transactional
    public TaskResponse update(UUID id, TaskRequest request) {
        Task task = find(id);
        apply(task, request);
        return TaskResponse.from(task);
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private void apply(Task task, TaskRequest request) {
        task.setProject(projectRepository.findById(request.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project", request.projectId())));
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setStatus(request.status() == null ? TaskStatus.TODO : request.status());
    }

    private Task find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task", id));
    }
}
