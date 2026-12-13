package com.sk.taskforge.project.persistence;

import com.sk.taskforge.project.domain.Projects;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Projects, UUID> {
    List<Projects> findByOrganisation_Id(UUID organisationId);
}
