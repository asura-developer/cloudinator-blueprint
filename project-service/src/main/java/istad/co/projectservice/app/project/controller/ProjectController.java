package istad.co.projectservice.app.project.controller;

import istad.co.projectservice.app.enviroment.dto.*;
import istad.co.projectservice.app.project.dto.CreateProjectRequest;
import istad.co.projectservice.app.project.dto.ProjectDTO;
import istad.co.projectservice.app.project.dto.UpdateProjectRequest;
import istad.co.projectservice.app.project.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    public ResponseEntity<List<ProjectDTO>> getAllProjects() {
        List<ProjectDTO> projects = projectService.getAllProjects();
        return ResponseEntity.ok(projects);
    }

    @PostMapping
    public ResponseEntity<ProjectDTO> createProject(@Valid @RequestBody CreateProjectRequest request) {
        ProjectDTO project = projectService.createProject(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(project);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectDTO> getProjectById(@PathVariable Long id) {
        ProjectDTO project = projectService.getProjectById(id);
        return ResponseEntity.ok(project);
    }

    @GetMapping("/slug/{slug}")
    public ResponseEntity<ProjectDTO> getProjectBySlug(@PathVariable String slug) {
        ProjectDTO project = projectService.getProjectBySlug(slug);
        return ResponseEntity.ok(project);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<ProjectDTO>> getUserProjects(@PathVariable Long userId) {
        List<ProjectDTO> projects = projectService.getUserProjects(userId);
        return ResponseEntity.ok(projects);
    }

    @GetMapping("/user/{userId}/paginated")
    public ResponseEntity<Page<ProjectDTO>> getUserProjectsPaginated(
            @PathVariable Long userId,
            Pageable pageable) {
        Page<ProjectDTO> projects = projectService.getUserProjectsPaginated(userId, pageable);
        return ResponseEntity.ok(projects);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProjectDTO> updateProject(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProjectRequest request) {
        ProjectDTO project = projectService.updateProject(id, request);
        return ResponseEntity.ok(project);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProject(@PathVariable Long id) {
        projectService.deleteProject(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/environments")
    public ResponseEntity<EnvironmentDTO> createEnvironment(
            @PathVariable Long id,
            @Valid @RequestBody CreateEnvironmentRequest request) {
        EnvironmentDTO environment = projectService.createEnvironment(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(environment);
    }

    @GetMapping("/{id}/environments")
    public ResponseEntity<List<EnvironmentDTO>> getProjectEnvironments(@PathVariable Long id) {
        List<EnvironmentDTO> environments = projectService.getProjectEnvironments(id);
        return ResponseEntity.ok(environments);
    }

    @PostMapping("/{id}/env-variables")
    public ResponseEntity<EnvironmentVariableDTO> addEnvironmentVariable(
            @PathVariable Long id,
            @Valid @RequestBody CreateEnvironmentVariableRequest request) {
        EnvironmentVariableDTO envVar = projectService.addEnvironmentVariable(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(envVar);
    }

    @GetMapping("/{id}/env-variables")
    public ResponseEntity<List<EnvironmentVariableDTO>> getEnvironmentVariables(
            @PathVariable Long id,
            @RequestParam(required = false) Long environmentId) {
        List<EnvironmentVariableDTO> variables = projectService.getProjectEnvironmentVariables(id, environmentId);
        return ResponseEntity.ok(variables);
    }

    @DeleteMapping("/env-variables/{id}")
    public ResponseEntity<Void> deleteEnvironmentVariable(@PathVariable Long id) {
        projectService.deleteEnvironmentVariable(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/domains")
    public ResponseEntity<DomainDTO> addDomain(
            @PathVariable Long id,
            @Valid @RequestBody AddDomainRequest request) {
        DomainDTO domain = projectService.addDomain(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(domain);
    }

    @GetMapping("/{id}/domains")
    public ResponseEntity<List<DomainDTO>> getProjectDomains(@PathVariable Long id) {
        List<DomainDTO> domains = projectService.getProjectDomains(id);
        return ResponseEntity.ok(domains);
    }
}

