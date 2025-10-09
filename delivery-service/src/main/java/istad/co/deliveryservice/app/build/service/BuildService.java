package istad.co.deliveryservice.app.build.service;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.BuildImageCmd;
import com.github.dockerjava.api.model.BuildResponseItem;
import com.github.dockerjava.core.command.BuildImageResultCallback;
import com.github.dockerjava.core.command.PushImageResultCallback;
import istad.co.deliveryservice.app.build.repository.BuildCacheRepository;
import istad.co.deliveryservice.app.build.repository.BuildConfigurationRepository;
import istad.co.deliveryservice.domain.BuildCache;
import istad.co.deliveryservice.domain.BuildConfiguration;
import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.exception.BuildException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class BuildService {

    private final BuildConfigurationRepository buildConfigRepository;
    private final BuildCacheRepository buildCacheRepository;
    private final DockerClient dockerClient;

    @Value("${build.cache.enabled:true}")
    private boolean cacheEnabled;

    @Value("${build.max-concurrent-builds:5}")
    private int maxConcurrentBuilds;

    @Value("${docker.registry.url:localhost:5000}")
    private String dockerRegistryUrl;

    private final Semaphore buildSemaphore = new Semaphore(5);

    private static final String WORKSPACE_BASE_PATH = "/tmp/paas-workspaces";

    /**
     * Clone repository from Git
     */
    public File cloneRepository(Deployment deployment) throws BuildException {
        try {
            File workspace = new File(String.format("%s/project-%d/deployment-%d",
                    WORKSPACE_BASE_PATH, deployment.getProjectId(), deployment.getId()));

            if (workspace.exists()) {
                deleteDirectory(workspace);
            }
            workspace.mkdirs();

            log.info("Cloning repository: {} to {}", deployment.getRepositoryUrl(), workspace.getAbsolutePath());

            Git.cloneRepository()
                    .setURI(deployment.getRepositoryUrl())
                    .setDirectory(workspace)
                    .setBranch(deployment.getBranch())
                    .call()
                    .close();

            log.info("Repository cloned successfully");
            return workspace;

        } catch (GitAPIException | IOException e) {
            throw new BuildException("Failed to clone repository: " + e.getMessage(), e);
        }
    }

    /**
     * Install project dependencies
     */
    public void installDependencies(Deployment deployment, File workspace) throws BuildException {
        log.info("Installing dependencies for project type: {}", deployment.getProjectType());

        try {
            String command = switch (deployment.getProjectType()) {
                case "REACT", "VUE", "NEXTJS" -> detectPackageManager(workspace) + " install";
                case "SPRING_BOOT" -> "mvn dependency:resolve";
                case "PYTHON" -> "pip install -r requirements.txt";
                default -> null;
            };

            if (command != null) {
                executeCommand(command, workspace, 300); // 5 minutes timeout
            }

            log.info("Dependencies installed successfully");

        } catch (Exception e) {
            throw new BuildException("Failed to install dependencies: " + e.getMessage(), e);
        }
    }

    /**
     * Build the project
     */
    public void buildProject(Deployment deployment, File workspace) throws BuildException {
        log.info("Building project type: {}", deployment.getProjectType());

        try {
            String buildCommand = deployment.getBuildCommand();

            if (buildCommand == null || buildCommand.isEmpty()) {
                buildCommand = getDefaultBuildCommand(deployment.getProjectType());
            }

            if (buildCommand != null) {
                executeCommand(buildCommand, workspace, 600); // 10 minutes timeout
            }

            log.info("Project built successfully");

        } catch (Exception e) {
            throw new BuildException("Failed to build project: " + e.getMessage(), e);
        }
    }

    /**
     * Create Docker image
     */
    public String createDockerImage(Deployment deployment, File workspace) throws BuildException {
        log.info("Creating Docker image for deployment: {}", deployment.getId());

        try {
            buildSemaphore.acquire();

            try {
                BuildConfiguration config = getBuildConfiguration(deployment.getProjectId());

                // Check cache
                if (cacheEnabled && config.getCacheEnabled()) {
                    String cacheHash = calculateCacheHash(workspace, deployment.getProjectType());
                    Optional<BuildCache> cache = buildCacheRepository.findValidCache(
                            deployment.getProjectId(),
                            cacheHash,
                            LocalDateTime.now()
                    );

                    if (cache.isPresent()) {
                        log.info("Build cache hit! Using cached image");
                        updateCacheUsage(cache.get());
                        return cache.get().getCacheLocation();
                    }
                }

                String imageTag = buildDockerImage(deployment, workspace, config);

                // Cache the build
                if (cacheEnabled && config.getCacheEnabled()) {
                    cacheBuild(deployment.getProjectId(), imageTag, workspace, deployment.getProjectType());
                }

                return imageTag;

            } finally {
                buildSemaphore.release();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BuildException("Build interrupted", e);
        } catch (Exception e) {
            throw new BuildException("Failed to create Docker image: " + e.getMessage(), e);
        }
    }

    /**
     * Push Docker image to registry
     */
    public void pushToRegistry(String imageTag) throws BuildException {
        log.info("Pushing image to registry: {}", imageTag);

        try {
            dockerClient.pushImageCmd(imageTag)
                    .exec(new PushImageResultCallback())
                    .awaitCompletion(10, TimeUnit.MINUTES);

            log.info("Image pushed successfully");

        } catch (Exception e) {
            throw new BuildException("Failed to push image to registry: " + e.getMessage(), e);
        }
    }

    /**
     * Cleanup workspace directory
     */
    public void cleanupWorkspace(Deployment deployment) {
        try {
            File workspace = new File(String.format("%s/project-%d/deployment-%d",
                    WORKSPACE_BASE_PATH, deployment.getProjectId(), deployment.getId()));

            if (workspace.exists()) {
                deleteDirectory(workspace);
                log.info("Workspace cleaned up: {}", workspace.getAbsolutePath());
            }

        } catch (Exception e) {
            log.warn("Failed to cleanup workspace: {}", e.getMessage());
        }
    }

    /**
     * Build Docker image with configuration
     */
    private String buildDockerImage(Deployment deployment, File workspace,
                                    BuildConfiguration config) throws BuildException {
        try {
            String imageTag = String.format("%s/project-%d:%s",
                    dockerRegistryUrl, deployment.getProjectId(), deployment.getCommitSha());

            log.info("Building Docker image: {}", imageTag);

            File dockerfile = new File(workspace, config.getDockerfilePath());
            if (!dockerfile.exists()) {
                dockerfile = createOptimizedDockerfile(deployment, workspace);
            }

            BuildImageCmd buildCmd = dockerClient.buildImageCmd()
                    .withDockerfile(dockerfile)
                    .withBaseDirectory(new File(workspace, config.getDockerContext()))
                    .withTags(new HashSet<>(Arrays.asList(imageTag)))
                    .withNoCache(false)
                    .withPull(true)
                    .withRemove(true);

            if (config.getUseBuildkit()) {
                buildCmd.withBuildArg("DOCKER_BUILDKIT", "1");
            }

            if (config.getBuildArgs() != null) {
                Map<String, String> buildArgs = parseBuildArgs(config.getBuildArgs());
                buildArgs.forEach(buildCmd::withBuildArg);
            }

            String imageId = buildCmd.exec(new BuildImageResultCallback() {
                @Override
                public void onNext(BuildResponseItem item) {
                    if (item.getStream() != null) {
                        log.debug("Build: {}", item.getStream().trim());
                    }
                    super.onNext(item);
                }
            }).awaitImageId();

            log.info("Docker image built successfully: {}", imageTag);
            return imageTag;

        } catch (Exception e) {
            throw new BuildException("Failed to build Docker image: " + e.getMessage(), e);
        }
    }

    /**
     * Create optimized Dockerfile based on project type
     */
    private File createOptimizedDockerfile(Deployment deployment, File workspace) throws IOException {
        String dockerfileContent = generateOptimizedDockerfile(
                deployment.getProjectType(),
                detectPackageManager(workspace)
        );

        File dockerfile = new File(workspace, "Dockerfile");
        Files.writeString(dockerfile.toPath(), dockerfileContent);

        log.info("Created optimized Dockerfile for: {}", deployment.getProjectType());
        return dockerfile;
    }

    /**
     * Generate optimized Dockerfile content
     */
    private String generateOptimizedDockerfile(String projectType, String packageManager) {
        return switch (projectType) {
            case "REACT", "VUE", "NEXTJS" -> generateNodeDockerfile(packageManager);
            case "SPRING_BOOT" -> generateSpringBootDockerfile();
            case "PYTHON" -> generatePythonDockerfile();
            default -> generateStaticDockerfile();
        };
    }

    private String generateNodeDockerfile(String packageManager) {
        return """
            FROM node:18-alpine AS builder
            WORKDIR /app
            COPY package*.json ./
            RUN %s install --frozen-lockfile
            COPY . .
            RUN %s run build
            
            FROM node:18-alpine AS production
            WORKDIR /app
            COPY --from=builder /app/package*.json ./
            COPY --from=builder /app/node_modules ./node_modules
            COPY --from=builder /app/build ./build
            USER node
            EXPOSE 3000
            CMD ["node", "build/index.js"]
            """.formatted(packageManager, packageManager);
    }

    private String generateSpringBootDockerfile() {
        return """
            FROM maven:3.9-eclipse-temurin-17 AS builder
            WORKDIR /app
            COPY pom.xml .
            RUN mvn dependency:go-offline
            COPY src ./src
            RUN mvn clean package -DskipTests
            
            FROM eclipse-temurin:17-jre-alpine AS production
            WORKDIR /app
            COPY --from=builder /app/target/*.jar app.jar
            RUN addgroup -S spring && adduser -S spring -G spring
            USER spring:spring
            EXPOSE 8080
            ENTRYPOINT ["java", "-jar", "app.jar"]
            """;
    }

    private String generatePythonDockerfile() {
        return """
            FROM python:3.11-slim AS builder
            WORKDIR /app
            COPY requirements.txt .
            RUN pip install --user --no-cache-dir -r requirements.txt
            
            FROM python:3.11-slim AS production
            WORKDIR /app
            COPY --from=builder /root/.local /root/.local
            COPY . .
            ENV PATH=/root/.local/bin:$PATH
            RUN useradd -m -u 1000 appuser && chown -R appuser:appuser /app
            USER appuser
            EXPOSE 8000
            CMD ["python", "app.py"]
            """;
    }

    private String generateStaticDockerfile() {
        return """
            FROM nginx:alpine AS production
            COPY . /usr/share/nginx/html
            RUN chown -R nginx:nginx /usr/share/nginx/html
            USER nginx
            EXPOSE 80
            CMD ["nginx", "-g", "daemon off;"]
            """;
    }

    /**
     * Execute shell command
     */
    private void executeCommand(String command, File workingDir, int timeoutSeconds) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("sh", "-c", command);
        pb.directory(workingDir);
        pb.redirectErrorStream(true);

        Process process = pb.start();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                log.debug("Command output: {}", line);
            }
        }

        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);

        if (!finished) {
            process.destroyForcibly();
            throw new BuildException("Command timed out after " + timeoutSeconds + " seconds");
        }

        int exitCode = process.exitValue();
        if (exitCode != 0) {
            throw new BuildException("Command failed with exit code: " + exitCode);
        }
    }

    /**
     * Get default build command for project type
     */
    private String getDefaultBuildCommand(String projectType) {
        return switch (projectType) {
            case "REACT", "VUE" -> "npm run build";
            case "NEXTJS" -> "npm run build && npm run export";
            case "SPRING_BOOT" -> "mvn clean package -DskipTests";
            case "PYTHON" -> null; // Python usually doesn't need build
            default -> null;
        };
    }

    /**
     * Calculate cache hash based on dependency files
     */
    private String calculateCacheHash(File workspace, String projectType) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        List<String> dependencyFiles = getDependencyFiles(projectType);

        for (String filename : dependencyFiles) {
            File file = new File(workspace, filename);
            if (file.exists()) {
                byte[] fileBytes = Files.readAllBytes(file.toPath());
                digest.update(fileBytes);
            }
        }

        byte[] hash = digest.digest();
        return Base64.getEncoder().encodeToString(hash);
    }

    private List<String> getDependencyFiles(String projectType) {
        return switch (projectType) {
            case "REACT", "VUE", "NEXTJS" ->
                    Arrays.asList("package.json", "package-lock.json", "yarn.lock");
            case "SPRING_BOOT" ->
                    Arrays.asList("pom.xml", "build.gradle");
            case "PYTHON" ->
                    Arrays.asList("requirements.txt", "Pipfile.lock");
            default -> Collections.emptyList();
        };
    }

    /**
     * Cache build result
     */
    private void cacheBuild(Long projectId, String imageTag, File workspace, String projectType) {
        try {
            String cacheHash = calculateCacheHash(workspace, projectType);

            BuildCache cache = BuildCache.builder()
                    .projectId(projectId)
                    .cacheHash(cacheHash)
                    .cacheType("DOCKER_IMAGE")
                    .cacheLocation(imageTag)
                    .expiresAt(LocalDateTime.now().plusDays(7))
                    .lastUsed(LocalDateTime.now())
                    .build();

            buildCacheRepository.save(cache);
            log.info("Build cached successfully");

        } catch (Exception e) {
            log.warn("Failed to cache build: {}", e.getMessage());
        }
    }

    private void updateCacheUsage(BuildCache cache) {
        cache.setLastUsed(LocalDateTime.now());
        buildCacheRepository.save(cache);
    }

    /**
     * Detect package manager from lock files
     */
    private String detectPackageManager(File workspace) {
        if (new File(workspace, "yarn.lock").exists()) {
            return "yarn";
        } else if (new File(workspace, "pnpm-lock.yaml").exists()) {
            return "pnpm";
        }
        return "npm";
    }

    /**
     * Parse build arguments from JSON string
     */
    private Map<String, String> parseBuildArgs(String buildArgsJson) {
        // Simple implementation - in production, use proper JSON parser
        Map<String, String> args = new HashMap<>();
        if (buildArgsJson != null && !buildArgsJson.isEmpty()) {
            // Parse JSON format: {"key1":"value1","key2":"value2"}
            String content = buildArgsJson.replaceAll("[{}\"\\s]", "");
            String[] pairs = content.split(",");
            for (String pair : pairs) {
                String[] keyValue = pair.split(":");
                if (keyValue.length == 2) {
                    args.put(keyValue[0], keyValue[1]);
                }
            }
        }
        return args;
    }

    /**
     * Get or create build configuration
     */
    private BuildConfiguration getBuildConfiguration(Long projectId) {
        return buildConfigRepository.findByProjectId(projectId)
                .orElseGet(() -> BuildConfiguration.builder()
                        .projectId(projectId)
                        .cacheEnabled(true)
                        .parallelBuilds(false)
                        .compressLayers(true)
                        .useBuildkit(true)
                        .dockerfilePath("Dockerfile")
                        .dockerContext(".")
                        .build());
    }

    /**
     * Delete directory recursively
     */
    private void deleteDirectory(File directory) throws IOException {
        if (directory.isDirectory()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    deleteDirectory(file);
                }
            }
        }
        if (!directory.delete()) {
            throw new IOException("Failed to delete: " + directory.getAbsolutePath());
        }
    }
}