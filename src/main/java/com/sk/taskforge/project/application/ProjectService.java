package com.sk.taskforge.project.application;

import com.sk.taskforge.common.exception.ResourceNotFoundException;
import com.sk.taskforge.organisation.persistence.IOrganisationRepository;
import com.sk.taskforge.project.domain.Projects;
import com.sk.taskforge.project.dto.ProjectRequest;
import com.sk.taskforge.project.dto.ProjectResponse;
import com.sk.taskforge.project.persistence.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository repository;
    private final IOrganisationRepository organisationRepository;

    public List<ProjectResponse> list(UUID organisationId) {
        List<Projects> projects = organisationId == null ? repository.findAll() : repository.findByOrganisation_Id(organisationId);
        return projects.stream().map(ProjectResponse::from).toList();
    }

    public ProjectResponse get(UUID id) {
        return ProjectResponse.from(find(id));
    }

    @Transactional
    public ProjectResponse create(ProjectRequest request) {
        Projects project = new Projects();
        apply(project, request);
        return ProjectResponse.from(repository.save(project));
    }

    @Transactional
    public ProjectResponse update(UUID id, ProjectRequest request) {
        Projects project = find(id);
        apply(project, request);
        return ProjectResponse.from(project);
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private void apply(Projects project, ProjectRequest request) {
        project.setOrganisation(organisationRepository.findById(request.organisationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organisation", request.organisationId())));
        project.setTitle(request.title());
    }

    private Projects find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Project", id));
    }
}
