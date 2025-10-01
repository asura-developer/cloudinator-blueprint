package istad.co.deliveryservice.app.build.service;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.BuildImageCmd;
import com.github.dockerjava.api.command.PushImageCmd;
import com.github.dockerjava.api.model.AuthConfig;
import com.github.dockerjava.api.model.BuildResponseItem;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import com.github.dockerjava.core.command.BuildImageResultCallback;
import com.github.dockerjava.core.command.PushImageResultCallback;
import istad.co.deliveryservice.app.nexus.service.NexusService;
import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.exception.BuildException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.core5.http.ParseException;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class BuildService {

    @Value("${docker.host:unix:///var/run/docker.sock}")
    private String dockerHost;

    @Value("${docker.registry.url}")
    private String registryUrl;

    @Value("${docker.registry.username}")
    private String registryUsername;

    @Value("${docker.registry.password}")
    private String registryPassword;

    @Value("${docker.registry.insecure:false}")
    private boolean registryInsecure;

    @Value("${git.workspace-base-path}")
    private String workspaceBasePath;

    @Value("${build.timeout-minutes:30}")
    private int buildTimeoutMinutes;

    private final NexusService nexusService;
    private DockerClient dockerClient;

    public BuildService(NexusService nexusService) {
        this.nexusService = nexusService;
    }

    @PostConstruct
    private void initializeDockerClient() {
        DefaultDockerClientConfig config = DefaultDockerClientConfig.createDefaultConfigBuilder()
                .withDockerHost(dockerHost)
                .build();

        ApacheDockerHttpClient httpClient = new ApacheDockerHttpClient.Builder()
                .dockerHost(config.getDockerHost())
                .sslConfig(config.getSSLConfig())
                .maxConnections(100)
                .connectionTimeout(Duration.ofSeconds(30))
                .responseTimeout(Duration.ofSeconds(45))
                .build();

        this.dockerClient = DockerClientImpl.getInstance(config, httpClient);

        log.info("Docker client initialized with host: {}", dockerHost);
    }

    /**
     * Clone Git repository
     */
    public File cloneRepository(Deployment deployment) throws BuildException {
        try {
            String workspacePath = String.format("%s/project-%d/deployment-%d",
                    workspaceBasePath, deployment.getProjectId(), deployment.getId());

            File workspaceDir = new File(workspacePath);
            if (workspaceDir.exists()) {
                deleteDirectory(workspaceDir.toPath());
            }
            workspaceDir.mkdirs();

            log.info("Cloning repository: {} to {}", deployment.getRepositoryUrl(), workspacePath);

            Git git = Git.cloneRepository()
                    .setURI(deployment.getRepositoryUrl())
                    .setDirectory(workspaceDir)
                    .setBranch(deployment.getBranch())
                    .setTimeout(300) // 5 minutes
                    .call();

            // Checkout specific commit if provided
            if (deployment.getCommitSha() != null) {
                git.checkout()
                        .setName(deployment.getCommitSha())
                        .call();
            }

            git.close();

            log.info("Repository cloned successfully");
            return workspaceDir;

        } catch (GitAPIException | IOException e) {
            throw new BuildException("Failed to clone repository: " + e.getMessage(), e);
        }
    }

    /**
     * Install dependencies based on project type
     */
    public void installDependencies(Deployment deployment, File workspace) throws BuildException {
        try {
            log.info("Installing dependencies for project type: {}", deployment.getProjectType());

            ProcessBuilder processBuilder;

            switch (deployment.getProjectType()) {
                case "NODEJS":
                case "REACT":
                case "NEXTJS":
                case "VUE":
                    // NPM install
                    processBuilder = new ProcessBuilder("npm", "install");
                    break;

                case "SPRING_BOOT":
                    // Maven install
                    processBuilder = new ProcessBuilder("mvn", "clean", "install", "-DskipTests");
                    break;

                case "PYTHON":
                    // Pip install
                    processBuilder = new ProcessBuilder("pip", "install", "-r", "requirements.txt");
                    break;

                default:
                    log.info("No dependency installation needed for project type: {}", deployment.getProjectType());
                    return;
            }

            processBuilder.directory(workspace);
            processBuilder.redirectErrorStream(true);

            Process process = processBuilder.start();
            boolean finished = process.waitFor(buildTimeoutMinutes, TimeUnit.MINUTES);

            if (!finished) {
                process.destroy();
                throw new BuildException("Dependency installation timed out");
            }

            if (process.exitValue() != 0) {
                throw new BuildException("Dependency installation failed with exit code: " + process.exitValue());
            }

            log.info("Dependencies installed successfully");

        } catch (IOException | InterruptedException e) {
            throw new BuildException("Failed to install dependencies: " + e.getMessage(), e);
        }
    }

    /**
     * Build project based on type
     */
    public void buildProject(Deployment deployment, File workspace) throws BuildException {
        try {
            log.info("Building project for type: {}", deployment.getProjectType());

            String buildCommand = deployment.getBuildCommand();
            if (buildCommand == null || buildCommand.isEmpty()) {
                buildCommand = getDefaultBuildCommand(deployment.getProjectType());
            }

            if (buildCommand == null) {
                log.info("No build command needed for project type: {}", deployment.getProjectType());
                return;
            }

            String[] commands = buildCommand.split(" ");
            ProcessBuilder processBuilder = new ProcessBuilder(commands);
            processBuilder.directory(workspace);
            processBuilder.redirectErrorStream(true);

            Process process = processBuilder.start();
            boolean finished = process.waitFor(buildTimeoutMinutes, TimeUnit.MINUTES);

            if (!finished) {
                process.destroy();
                throw new BuildException("Build timed out");
            }

            if (process.exitValue() != 0) {
                throw new BuildException("Build failed with exit code: " + process.exitValue());
            }

            log.info("Project built successfully");

            // Upload build artifacts to Nexus
            uploadBuildArtifacts(deployment, workspace);

        } catch (IOException | InterruptedException e) {
            throw new BuildException("Failed to build project: " + e.getMessage(), e);
        }
    }

    /**
     * Create Docker image
     */
    public String createDockerImage(Deployment deployment, File workspace) throws BuildException {
        try {
            String imageTag = String.format("%s/project-%d:%s",
                    registryUrl, deployment.getProjectId(), deployment.getCommitSha());

            log.info("Creating Docker image: {}", imageTag);

            // Create Dockerfile if not exists
            File dockerfile = new File(workspace, "Dockerfile");
            if (!dockerfile.exists()) {
                createDefaultDockerfile(deployment, workspace);
            }

            Set<String> tags = new HashSet<>();
            tags.add(imageTag);

            BuildImageCmd buildImageCmd = dockerClient.buildImageCmd()
                    .withDockerfile(dockerfile)
                    .withBaseDirectory(workspace)
                    .withTags(tags)
                    .withNoCache(false)
                    .withPull(true);

            String imageId = buildImageCmd.exec(new BuildImageResultCallback() {
                @Override
                public void onNext(BuildResponseItem item) {
                    if (item.getStream() != null) {
                        log.debug("Docker build: {}", item.getStream().trim());
                    }
                    super.onNext(item);
                }
            }).awaitImageId();

            log.info("Docker image created successfully: {}", imageTag);

            return imageTag;

        } catch (Exception e) {
            throw new BuildException("Failed to create Docker image: " + e.getMessage(), e);
        }
    }

    /**
     * Push Docker image to registry
     */
    public void pushToRegistry(String imageTag) throws BuildException {
        try {
            log.info("Pushing image to registry: {}", imageTag);

            AuthConfig authConfig = new AuthConfig()
                    .withUsername(registryUsername)
                    .withPassword(registryPassword)
                    .withRegistryAddress(registryUrl);

            PushImageCmd pushImageCmd = dockerClient.pushImageCmd(imageTag)
                    .withAuthConfig(authConfig);

            pushImageCmd.exec(new PushImageResultCallback())
                    .awaitCompletion(10, TimeUnit.MINUTES);

            log.info("Image pushed successfully to registry");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BuildException("Failed to push image: " + e.getMessage(), e);
        } catch (Exception e) {
            throw new BuildException("Failed to push image: " + e.getMessage(), e);
        }
    }

    /**
     * Upload build artifacts to Nexus
     */
    private void uploadBuildArtifacts(Deployment deployment, File workspace) {
        try {
            // Upload build output directory
            String outputDir = deployment.getOutputDirectory() != null
                    ? deployment.getOutputDirectory()
                    : getDefaultOutputDirectory(deployment.getProjectType());

            if (outputDir != null) {
                File buildOutput = new File(workspace, outputDir);
                if (buildOutput.exists() && buildOutput.isDirectory()) {
                    zipAndUpload(buildOutput, deployment.getProjectId().toString(),
                            deployment.getId().toString());
                }
            }

        } catch (Exception e) {
            log.warn("Failed to upload build artifacts: {}", e.getMessage());
        }
    }

    private void zipAndUpload(File directory, String projectId, String deploymentId) throws IOException {
        // Create zip file
        File zipFile = File.createTempFile("build-", ".zip");
        try {
            // Zip directory (implement zipping logic)
            log.info("Uploading build artifacts to Nexus");
            nexusService.uploadArtifact(zipFile, projectId, deploymentId);
        } catch (ParseException e) {
            throw new RuntimeException(e);
        } finally {
            zipFile.delete();
        }
    }

    private String getDefaultBuildCommand(String projectType) {
        return switch (projectType) {
            case "REACT", "VUE" -> "npm run build";
            case "NEXTJS" -> "npm run build";
            case "SPRING_BOOT" -> "mvn package -DskipTests";
            case "PYTHON" -> null; // No build needed
            default -> null;
        };
    }

    private String getDefaultOutputDirectory(String projectType) {
        return switch (projectType) {
            case "REACT", "VUE" -> "build";
            case "NEXTJS" -> ".next";
            case "SPRING_BOOT" -> "target";
            default -> null;
        };
    }

    private void createDefaultDockerfile(Deployment deployment, File workspace) throws IOException {
        String dockerfileContent = generateDockerfileContent(deployment.getProjectType());
        File dockerfile = new File(workspace, "Dockerfile");
        Files.writeString(dockerfile.toPath(), dockerfileContent);
        log.info("Created default Dockerfile for project type: {}", deployment.getProjectType());
    }

    private String generateDockerfileContent(String projectType) {
        return switch (projectType) {
            case "REACT", "VUE", "NEXTJS" -> """
                FROM node:18-alpine
                WORKDIR /app
                COPY package*.json ./
                RUN npm install
                COPY . .
                RUN npm run build
                RUN npm install -g serve
                EXPOSE 3000
                CMD ["serve", "-s", "build", "-l", "3000"]
                """;
            case "SPRING_BOOT" -> """
                FROM openjdk:17-jdk-slim
                WORKDIR /app
                COPY target/*.jar app.jar
                EXPOSE 8080
                ENTRYPOINT ["java", "-jar", "app.jar"]
                """;
            case "PYTHON" -> """
                FROM python:3.11-slim
                WORKDIR /app
                COPY requirements.txt .
                RUN pip install --no-cache-dir -r requirements.txt
                COPY . .
                EXPOSE 8000
                CMD ["python", "app.py"]
                """;
            default -> """
                FROM nginx:alpine
                COPY . /usr/share/nginx/html
                EXPOSE 80
                CMD ["nginx", "-g", "daemon off;"]
                """;
        };
    }

    private void deleteDirectory(Path path) throws IOException {
        if (Files.exists(path)) {
            Files.walk(path)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (IOException e) {
                            log.warn("Failed to delete: {}", p);
                        }
                    });
        }
    }

    public void cleanupWorkspace(Deployment deployment) {
        try {
            String workspacePath = String.format("%s/project-%d/deployment-%d",
                    workspaceBasePath, deployment.getProjectId(), deployment.getId());

            File workspaceDir = new File(workspacePath);
            if (workspaceDir.exists()) {
                deleteDirectory(workspaceDir.toPath());
                log.info("Workspace cleaned up: {}", workspacePath);
            }
        } catch (IOException e) {
            log.warn("Failed to cleanup workspace: {}", e.getMessage());
        }
    }
}
