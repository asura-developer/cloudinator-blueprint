package istad.co.projectservice.app.project.service;

import istad.co.projectservice.app.enviroment.dto.*;
import istad.co.projectservice.domain.Domain;
import istad.co.projectservice.domain.Environment;
import istad.co.projectservice.domain.EnvironmentVariable;
import istad.co.projectservice.domain.Project;
import istad.co.projectservice.domain.status.ProjectStatus;
import istad.co.projectservice.app.enviroment.repository.DomainRepository;
import istad.co.projectservice.app.enviroment.repository.EnvironmentRepository;
import istad.co.projectservice.app.enviroment.repository.EnvironmentVariableRepository;
import istad.co.projectservice.event.ProjectEvent;
import istad.co.projectservice.exception.DuplicateResourceException;
import istad.co.projectservice.exception.ResourceNotFoundException;
import istad.co.projectservice.app.project.dto.CreateProjectRequest;
import istad.co.projectservice.app.project.dto.ProjectDTO;
import istad.co.projectservice.app.project.dto.UpdateProjectRequest;
import istad.co.projectservice.app.project.repository.ProjectRepository;
import istad.co.projectservice.util.EncryptionUtil;
import istad.co.projectservice.util.SlugGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectServiceImpl implements ProjectService{

    private final ProjectRepository projectRepository;
    private final EnvironmentRepository environmentRepository;
    private final EnvironmentVariableRepository environmentVariableRepository;
    private final DomainRepository domainRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final EncryptionUtil encryptionUtil;

    private static final String PROJECT_EVENTS_TOPIC = "project-events";


    @Override
    public List<ProjectDTO> getAllProjects() {
        return projectRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProjectDTO createProject(CreateProjectRequest request) {
        log.info("Creating project: {} for user: {}", request.getName(), request.getUserId());

        // Generate unique slug
        String slug = SlugGenerator.generateSlug(request.getName());
        int counter = 1;
        while (projectRepository.existsBySlug(slug)) {
            slug = SlugGenerator.generateSlug(request.getName()) + "-" + counter++;
        }

        // Create project
        Project project = Project.builder()
                .name(request.getName())
                .description(request.getDescription())
                .slug(slug)
                .userId(request.getUserId())
                .teamId(request.getTeamId())
                .type(request.getType())
                .framework(request.getFramework())
                .status(ProjectStatus.ACTIVE)
                .repositoryUrl(request.getRepositoryUrl())
                .repositoryProvider(request.getRepositoryProvider())
                .defaultBranch(request.getDefaultBranch())
                .buildCommand(request.getBuildCommand())
                .outputDirectory(request.getOutputDirectory())
                .installCommand(request.getInstallCommand())
                .rootDirectory(request.getRootDirectory())
                .nodeVersion(request.getNodeVersion())
                .javaVersion(request.getJavaVersion())
                .autoDeploy(request.getAutoDeploy())
                .build();

        project = projectRepository.save(project);

        // Create default production environment
        Environment prodEnv = Environment.builder()
                .name("production")
                .description("Production environment")
                .project(project)
                .branchPattern(request.getDefaultBranch())
                .isProduction(true)
                .autoDeploy(request.getAutoDeploy())
                .build();

        environmentRepository.save(prodEnv);

        // Publish event
        publishProjectEvent("project.created", project);

        log.info("Project created successfully: {}", project.getId());
        return mapToDTO(project);
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectDTO getProjectById(Long id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        return mapToDTO(project);
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectDTO getProjectBySlug(String slug) {
        Project project = projectRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        return mapToDTO(project);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectDTO> getUserProjects(Long userId) {
        return projectRepository.findByUserIdAndStatus(userId, ProjectStatus.ACTIVE)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProjectDTO> getUserProjectsPaginated(Long userId, Pageable pageable) {
        return projectRepository.findByUserIdAndStatus(userId, ProjectStatus.ACTIVE, pageable)
                .map(this::mapToDTO);
    }

    @Override
    @Transactional
    public ProjectDTO updateProject(Long id, UpdateProjectRequest request) {
        log.info("Updating project: {}", id);

        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        // Update fields
        if (request.getName() != null) {
            project.setName(request.getName());
        }
        if (request.getDescription() != null) {
            project.setDescription(request.getDescription());
        }
        if (request.getFramework() != null) {
            project.setFramework(request.getFramework());
        }
        if (request.getBuildCommand() != null) {
            project.setBuildCommand(request.getBuildCommand());
        }
        if (request.getOutputDirectory() != null) {
            project.setOutputDirectory(request.getOutputDirectory());
        }
        if (request.getInstallCommand() != null) {
            project.setInstallCommand(request.getInstallCommand());
        }
        if (request.getRootDirectory() != null) {
            project.setRootDirectory(request.getRootDirectory());
        }
        if (request.getNodeVersion() != null) {
            project.setNodeVersion(request.getNodeVersion());
        }
        if (request.getJavaVersion() != null) {
            project.setJavaVersion(request.getJavaVersion());
        }
        if (request.getAutoDeploy() != null) {
            project.setAutoDeploy(request.getAutoDeploy());
        }

        project = projectRepository.save(project);

        // Publish event
        publishProjectEvent("project.updated", project);

        log.info("Project updated successfully: {}", id);
        return mapToDTO(project);
    }


    @Override
    @Transactional
    public void deleteProject(Long id) {
        log.info("Deleting project: {}", id);

        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        // Soft delete
        project.setStatus(ProjectStatus.DELETED);
        projectRepository.save(project);

        // Publish event
        publishProjectEvent("project.deleted", project);

        log.info("Project deleted successfully: {}", id);
    }


    @Override
    @Transactional
    public EnvironmentDTO createEnvironment(Long projectId, CreateEnvironmentRequest request) {
        log.info("Creating environment: {} for project: {}", request.getName(), projectId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        // Check if environment with same name exists
        Optional<Environment> existing = environmentRepository.findByProjectIdAndName(projectId, request.getName());
        if (existing.isPresent()) {
            throw new DuplicateResourceException("Environment with this name already exists");
        }

        Environment environment = Environment.builder()
                .name(request.getName())
                .description(request.getDescription())
                .project(project)
                .branchPattern(request.getBranchPattern())
                .isProduction(request.getIsProduction())
                .autoDeploy(request.getAutoDeploy())
                .build();

        environment = environmentRepository.save(environment);

        log.info("Environment created successfully: {}", environment.getId());
        return mapEnvironmentToDTO(environment);
    }


    @Override
    @Transactional(readOnly = true)
    public List<EnvironmentDTO> getProjectEnvironments(Long projectId) {
        return environmentRepository.findByProjectId(projectId)
                .stream()
                .map(this::mapEnvironmentToDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public EnvironmentVariableDTO addEnvironmentVariable(Long projectId, CreateEnvironmentVariableRequest request) {
        log.info("Adding environment variable: {} for project: {}", request.getKey(), projectId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        Environment environment = null;
        if (request.getEnvironmentId() != null) {
            environment = environmentRepository.findById(request.getEnvironmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Environment not found"));
        }

        // Check for duplicates
        if (request.getEnvironmentId() != null) {
            Optional<EnvironmentVariable> existing = environmentVariableRepository
                    .findByProjectIdAndKeyAndEnvironmentId(projectId, request.getKey(), request.getEnvironmentId());
            if (existing.isPresent()) {
                throw new DuplicateResourceException("Environment variable with this key already exists");
            }
        } else {
            Optional<EnvironmentVariable> existing = environmentVariableRepository
                    .findByProjectIdAndKeyAndEnvironmentIdIsNull(projectId, request.getKey());
            if (existing.isPresent()) {
                throw new DuplicateResourceException("Environment variable with this key already exists");
            }
        }

        String value = request.getValue();
        boolean isEncrypted = false;

        if (request.getEncrypt()) {
            value = encryptionUtil.encrypt(value);
            isEncrypted = true;
        }

        EnvironmentVariable envVar = EnvironmentVariable.builder()
                .project(project)
                .environment(environment)
                .key(request.getKey())
                .value(value)
                .isEncrypted(isEncrypted)
                .isSystem(false)
                .build();

        envVar = environmentVariableRepository.save(envVar);

        log.info("Environment variable added successfully: {}", envVar.getId());
        return mapEnvVarToDTO(envVar);
    }


    @Override
    @Transactional(readOnly = true)
    public List<EnvironmentVariableDTO> getProjectEnvironmentVariables(Long projectId, Long environmentId) {
        List<EnvironmentVariable> variables;

        if (environmentId != null) {
            variables = environmentVariableRepository.findByProjectIdAndEnvironmentId(projectId, environmentId);
        } else {
            variables = environmentVariableRepository.findByProjectId(projectId);
        }

        return variables.stream()
                .map(this::mapEnvVarToDTO)
                .collect(Collectors.toList());
    }


    @Override
    @Transactional
    public void deleteEnvironmentVariable(Long id) {
        log.info("Deleting environment variable: {}", id);

        EnvironmentVariable envVar = environmentVariableRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Environment variable not found"));

        environmentVariableRepository.delete(envVar);

        log.info("Environment variable deleted successfully: {}", id);
    }


    @Override
    @Transactional
    public DomainDTO addDomain(Long projectId, AddDomainRequest request) {
        log.info("Adding domain: {} to project: {}", request.getDomain(), projectId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        // Check if domain already exists
        if (domainRepository.existsByDomain(request.getDomain())) {
            throw new DuplicateResourceException("Domain already in use");
        }

        Environment environment = null;
        if (request.getEnvironmentId() != null) {
            environment = environmentRepository.findById(request.getEnvironmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Environment not found"));
        }

        // Generate verification record
        String verificationRecord = UUID.randomUUID().toString();

        Domain domain = Domain.builder()
                .domain(request.getDomain())
                .project(project)
                .environment(environment)
                .sslEnabled(request.getEnableSsl())
                .verified(false)
                .verificationRecord(verificationRecord)
                .build();

        domain = domainRepository.save(domain);

        log.info("Domain added successfully: {}", domain.getId());
        return mapDomainToDTO(domain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DomainDTO> getProjectDomains(Long projectId) {
        return domainRepository.findByProjectId(projectId)
                .stream()
                .map(this::mapDomainToDTO)
                .collect(Collectors.toList());
    }

    private void publishProjectEvent(String eventType, Project project) {
        ProjectEvent event = ProjectEvent.builder()
                .eventType(eventType)
                .projectId(project.getId())
                .projectName(project.getName())
                .projectSlug(project.getSlug())
                .userId(project.getUserId())
                .teamId(project.getTeamId())
                .timestamp(LocalDateTime.now())
                .build();

        kafkaTemplate.send(PROJECT_EVENTS_TOPIC, event);
        log.info("Published event: {} for project: {}", eventType, project.getId());
    }

    private ProjectDTO mapToDTO(Project project) {
        List<EnvironmentDTO> environments = environmentRepository.findByProjectId(project.getId())
                .stream()
                .map(this::mapEnvironmentToDTO)
                .collect(Collectors.toList());

        return ProjectDTO.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .slug(project.getSlug())
                .userId(project.getUserId())
                .teamId(project.getTeamId())
                .type(project.getType())
                .framework(project.getFramework())
                .status(project.getStatus())
                .repositoryUrl(project.getRepositoryUrl())
                .repositoryProvider(project.getRepositoryProvider())
                .defaultBranch(project.getDefaultBranch())
                .buildCommand(project.getBuildCommand())
                .outputDirectory(project.getOutputDirectory())
                .installCommand(project.getInstallCommand())
                .rootDirectory(project.getRootDirectory())
                .nodeVersion(project.getNodeVersion())
                .javaVersion(project.getJavaVersion())
                .autoDeploy(project.getAutoDeploy())
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .environments(environments)
                .build();
    }

    private EnvironmentDTO mapEnvironmentToDTO(Environment environment) {
        return EnvironmentDTO.builder()
                .id(environment.getId())
                .name(environment.getName())
                .description(environment.getDescription())
                .branchPattern(environment.getBranchPattern())
                .url(environment.getUrl())
                .isProduction(environment.getIsProduction())
                .autoDeploy(environment.getAutoDeploy())
                .createdAt(environment.getCreatedAt())
                .build();
    }

    private EnvironmentVariableDTO mapEnvVarToDTO(EnvironmentVariable envVar) {
        String value = envVar.getValue();

        // Decrypt if encrypted (for display purposes, mask it)
        if (envVar.getIsEncrypted()) {
            value = "********"; // Don't expose encrypted values
        }

        return EnvironmentVariableDTO.builder()
                .id(envVar.getId())
                .key(envVar.getKey())
                .value(value)
                .environmentId(envVar.getEnvironment() != null ? envVar.getEnvironment().getId() : null)
                .environmentName(envVar.getEnvironment() != null ? envVar.getEnvironment().getName() : "All")
                .isEncrypted(envVar.getIsEncrypted())
                .isSystem(envVar.getIsSystem())
                .build();
    }

    private DomainDTO mapDomainToDTO(Domain domain) {
        return DomainDTO.builder()
                .id(domain.getId())
                .domain(domain.getDomain())
                .projectId(domain.getProject().getId())
                .environmentId(domain.getEnvironment() != null ? domain.getEnvironment().getId() : null)
                .sslEnabled(domain.getSslEnabled())
                .verified(domain.getVerified())
                .verificationRecord(domain.getVerificationRecord())
                .build();
    }

}
