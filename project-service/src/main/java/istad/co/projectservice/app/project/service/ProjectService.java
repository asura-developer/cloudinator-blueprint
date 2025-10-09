package istad.co.projectservice.app.project.service;

import istad.co.projectservice.app.enviroment.dto.*;
import istad.co.projectservice.app.project.dto.CreateProjectRequest;
import istad.co.projectservice.app.project.dto.ProjectDTO;
import istad.co.projectservice.app.project.dto.UpdateProjectRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ProjectService {

    List<ProjectDTO> getAllProjects();

    ProjectDTO createProject(CreateProjectRequest request);

    ProjectDTO getProjectById(Long id);

    ProjectDTO getProjectBySlug(String slug);

    List<ProjectDTO> getUserProjects(Long userId);

    Page<ProjectDTO> getUserProjectsPaginated(Long userId, Pageable pageable);

    ProjectDTO updateProject(Long id, UpdateProjectRequest request);

    void deleteProject(Long id);

    EnvironmentDTO createEnvironment(Long projectId, CreateEnvironmentRequest request);

    List<EnvironmentDTO> getProjectEnvironments(Long projectId);

    EnvironmentVariableDTO addEnvironmentVariable(Long projectId, CreateEnvironmentVariableRequest request);

    List<EnvironmentVariableDTO> getProjectEnvironmentVariables(Long projectId, Long environmentId);

    void deleteEnvironmentVariable(Long id);

    DomainDTO addDomain(Long projectId, AddDomainRequest request);

    List<DomainDTO> getProjectDomains(Long projectId);
}
