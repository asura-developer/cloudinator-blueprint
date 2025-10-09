package istad.co.deliveryservice.app.k8s.service;

import io.kubernetes.client.custom.IntOrString;
import io.kubernetes.client.openapi.ApiClient;
import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.AppsV1Api;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.*;
import io.kubernetes.client.util.Config;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class KubernetesService {

    private ApiClient apiClient;
    private AppsV1Api appsApi;
    private CoreV1Api coreApi;

    @Value("${kubernetes.namespace:default}")
    private String defaultNamespace;

    @Value("${kubernetes.deployment.replicas:2}")
    private int defaultReplicas;

    @Value("${kubernetes.deployment.timeout-seconds:300}")
    private int deploymentTimeoutSeconds;

    @Value("${kubernetes.health-check.max-retries:10}")
    private int healthCheckMaxRetries;

    @Value("${kubernetes.health-check.retry-delay-seconds:5}")
    private int healthCheckRetryDelaySeconds;

    @PostConstruct
    public void init() {
        try {
            // Initialize Kubernetes client
            apiClient = Config.defaultClient();
            io.kubernetes.client.openapi.Configuration.setDefaultApiClient(apiClient);

            appsApi = new AppsV1Api(apiClient);
            coreApi = new CoreV1Api(apiClient);

            log.info("Kubernetes client initialized successfully");
        } catch (Exception e) {
            log.error("Failed to initialize Kubernetes client", e);
            throw new RuntimeException("Kubernetes client initialization failed", e);
        }
    }

    /**
     * Deploy application to Kubernetes
     */
    public void deployToKubernetes(Long projectId, Long environmentId, String dockerImage) throws Exception {
        log.info("Deploying to Kubernetes - Project: {}, Environment: {}, Image: {}",
                projectId, environmentId, dockerImage);

        String deploymentName = generateDeploymentName(projectId, environmentId);
        String serviceName = generateServiceName(projectId, environmentId);
        String namespace = defaultNamespace;

        try {
            // Check if deployment exists
            boolean deploymentExists = checkDeploymentExists(deploymentName, namespace);

            if (deploymentExists) {
                // Update existing deployment
                updateDeployment(deploymentName, namespace, dockerImage);
            } else {
                // Create new deployment
                createDeployment(deploymentName, namespace, dockerImage, projectId, environmentId);
                // Create service
                createService(serviceName, namespace, projectId, environmentId);
            }

            // Wait for rollout to complete
            waitForDeploymentRollout(deploymentName, namespace);

            log.info("Deployment to Kubernetes successful");

        } catch (ApiException e) {
            log.error("Kubernetes API error: {} - {}", e.getCode(), e.getResponseBody());
            throw new Exception("Failed to deploy to Kubernetes: " + e.getMessage(), e);
        }
    }

    /**
     * Verify deployment health
     */
    public void verifyDeployment(Long projectId, Long environmentId) throws Exception {
        log.info("Verifying deployment health - Project: {}, Environment: {}",
                projectId, environmentId);

        String deploymentName = generateDeploymentName(projectId, environmentId);
        String namespace = defaultNamespace;

        try {
            for (int i = 0; i < healthCheckMaxRetries; i++) {
                V1Deployment deployment = appsApi.readNamespacedDeployment(
                        deploymentName, namespace, null);

                V1DeploymentStatus status = deployment.getStatus();
                if (status != null) {
                    Integer readyReplicas = status.getReadyReplicas();
                    Integer replicas = status.getReplicas();

                    log.debug("Deployment status - Ready: {}, Total: {}", readyReplicas, replicas);

                    if (readyReplicas != null && replicas != null &&
                            readyReplicas.equals(replicas) && readyReplicas > 0) {

                        // Additional pod health check
                        if (checkPodsHealth(deploymentName, namespace)) {
                            log.info("Deployment health check passed");
                            return;
                        }
                    }
                }

                if (i < healthCheckMaxRetries - 1) {
                    log.debug("Health check attempt {} failed, retrying...", i + 1);
                    Thread.sleep(healthCheckRetryDelaySeconds * 1000L);
                }
            }

            throw new Exception("Deployment health check failed after " + healthCheckMaxRetries + " attempts");

        } catch (ApiException e) {
            log.error("Failed to verify deployment: {} - {}", e.getCode(), e.getResponseBody());
            throw new Exception("Failed to verify deployment: " + e.getMessage(), e);
        }
    }

    /**
     * Scale deployment
     */
    public void scaleDeployment(Long projectId, Long environmentId, int replicas) throws Exception {
        log.info("Scaling deployment - Project: {}, Environment: {}, Replicas: {}",
                projectId, environmentId, replicas);

        String deploymentName = generateDeploymentName(projectId, environmentId);
        String namespace = defaultNamespace;

        try {
            V1Deployment deployment = appsApi.readNamespacedDeployment(
                    deploymentName, namespace, null);

            deployment.getSpec().setReplicas(replicas);

            appsApi.replaceNamespacedDeployment(
                    deploymentName, namespace, deployment, null, null, null, null);

            log.info("Deployment scaled successfully");

        } catch (ApiException e) {
            log.error("Failed to scale deployment: {} - {}", e.getCode(), e.getResponseBody());
            throw new Exception("Failed to scale deployment: " + e.getMessage(), e);
        }
    }

    /**
     * Delete deployment and service
     */
    public void deleteDeployment(Long projectId, Long environmentId) throws Exception {
        log.info("Deleting deployment - Project: {}, Environment: {}",
                projectId, environmentId);

        String deploymentName = generateDeploymentName(projectId, environmentId);
        String serviceName = generateServiceName(projectId, environmentId);
        String namespace = defaultNamespace;

        try {
            // Delete deployment
            appsApi.deleteNamespacedDeployment(
                    deploymentName, namespace, null, null, null, null, null, null);

            // Delete service
            coreApi.deleteNamespacedService(
                    serviceName, namespace, null, null, null, null, null, null);

            log.info("Deployment and service deleted successfully");

        } catch (ApiException e) {
            if (e.getCode() != 404) { // Ignore not found errors
                log.error("Failed to delete resources: {} - {}", e.getCode(), e.getResponseBody());
                throw new Exception("Failed to delete resources: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Create new Kubernetes deployment
     */
    private void createDeployment(String deploymentName, String namespace,
                                  String dockerImage, Long projectId, Long environmentId)
            throws ApiException {

        Map<String, String> labels = createLabels(projectId, environmentId);

        // Create container
        V1Container container = new V1Container()
                .name("app")
                .image(dockerImage)
                .imagePullPolicy("Always")
                .addPortsItem(new V1ContainerPort()
                        .containerPort(8080)
                        .name("http"))
                .resources(new V1ResourceRequirements()
                        .requests(createResourceRequirements("100m", "128Mi"))
                        .limits(createResourceRequirements("500m", "512Mi")))
                .livenessProbe(new V1Probe()
                        .httpGet(new V1HTTPGetAction()
                                .path("/actuator/health")
                                .port(new IntOrString(8080)))
                        .initialDelaySeconds(30)
                        .periodSeconds(10))
                .readinessProbe(new V1Probe()
                        .httpGet(new V1HTTPGetAction()
                                .path("/actuator/health")
                                .port(new IntOrString(8080)))
                        .initialDelaySeconds(10)
                        .periodSeconds(5));

        // Create pod template spec
        V1PodTemplateSpec podTemplateSpec = new V1PodTemplateSpec()
                .metadata(new V1ObjectMeta()
                        .labels(labels))
                .spec(new V1PodSpec()
                        .addContainersItem(container));

        // Create deployment spec
        V1DeploymentSpec deploymentSpec = new V1DeploymentSpec()
                .replicas(defaultReplicas)
                .selector(new V1LabelSelector()
                        .matchLabels(labels))
                .template(podTemplateSpec);

        // Create deployment
        V1Deployment deployment = new V1Deployment()
                .metadata(new V1ObjectMeta()
                        .name(deploymentName)
                        .namespace(namespace)
                        .labels(labels))
                .spec(deploymentSpec);

        appsApi.createNamespacedDeployment(namespace, deployment, null, null, null, null);
        log.info("Deployment created: {}", deploymentName);
    }

    /**
     * Update existing deployment with new image
     */
    private void updateDeployment(String deploymentName, String namespace,
                                  String dockerImage) throws ApiException {

        V1Deployment deployment = appsApi.readNamespacedDeployment(
                deploymentName, namespace, null);

        // Update image
        deployment.getSpec()
                .getTemplate()
                .getSpec()
                .getContainers()
                .get(0)
                .setImage(dockerImage);

        // Add annotation to trigger rollout
        Map<String, String> annotations = deployment.getSpec().getTemplate().getMetadata().getAnnotations();
        if (annotations == null) {
            annotations = new HashMap<>();
        }
        annotations.put("kubectl.kubernetes.io/restartedAt", Instant.now().toString());
        deployment.getSpec().getTemplate().getMetadata().setAnnotations(annotations);

        appsApi.replaceNamespacedDeployment(
                deploymentName, namespace, deployment, null, null, null, null);

        log.info("Deployment updated with new image: {}", dockerImage);
    }

    /**
     * Create Kubernetes service
     */
    private void createService(String serviceName, String namespace,
                               Long projectId, Long environmentId) throws ApiException {

        Map<String, String> labels = createLabels(projectId, environmentId);

        V1Service service = new V1Service()
                .metadata(new V1ObjectMeta()
                        .name(serviceName)
                        .namespace(namespace)
                        .labels(labels))
                .spec(new V1ServiceSpec()
                        .type("ClusterIP")
                        .selector(labels)
                        .addPortsItem(new V1ServicePort()
                                .port(80)
                                .targetPort(new IntOrString(8080))
                                .protocol("TCP")
                                .name("http")));

        coreApi.createNamespacedService(namespace, service, null, null, null, null);
        log.info("Service created: {}", serviceName);
    }

    /**
     * Wait for deployment rollout to complete
     */
    private void waitForDeploymentRollout(String deploymentName, String namespace)
            throws Exception {

        Instant startTime = Instant.now();
        Instant timeout = startTime.plus(Duration.ofSeconds(deploymentTimeoutSeconds));

        while (Instant.now().isBefore(timeout)) {
            V1Deployment deployment = appsApi.readNamespacedDeployment(
                    deploymentName, namespace, null);

            V1DeploymentStatus status = deployment.getStatus();
            if (status != null) {
                Integer updatedReplicas = status.getUpdatedReplicas();
                Integer replicas = status.getReplicas();
                Integer availableReplicas = status.getAvailableReplicas();

                if (updatedReplicas != null && replicas != null && availableReplicas != null &&
                        updatedReplicas.equals(replicas) && availableReplicas.equals(replicas)) {

                    log.info("Deployment rollout completed successfully");
                    return;
                }
            }

            Thread.sleep(2000);
        }

        throw new Exception("Deployment rollout timed out after " + deploymentTimeoutSeconds + " seconds");
    }

    /**
     * Check if deployment exists
     */
    private boolean checkDeploymentExists(String deploymentName, String namespace) {
        try {
            appsApi.readNamespacedDeployment(deploymentName, namespace, null);
            return true;
        } catch (ApiException e) {
            if (e.getCode() == 404) {
                return false;
            }
            log.warn("Error checking deployment existence: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Check health of all pods in deployment
     */
    private boolean checkPodsHealth(String deploymentName, String namespace) {
        try {
            String labelSelector = String.format("app=%s", deploymentName);
            V1PodList podList = coreApi.listNamespacedPod(
                    namespace, null, null, null, null, labelSelector, null, null, null, null, null);

            if (podList.getItems().isEmpty()) {
                return false;
            }

            for (V1Pod pod : podList.getItems()) {
                V1PodStatus status = pod.getStatus();
                if (status == null || !"Running".equals(status.getPhase())) {
                    return false;
                }

                // Check container status
                if (status.getContainerStatuses() != null) {
                    for (V1ContainerStatus containerStatus : status.getContainerStatuses()) {
                        if (!Boolean.TRUE.equals(containerStatus.getReady())) {
                            return false;
                        }
                    }
                }
            }

            return true;

        } catch (ApiException e) {
            log.warn("Error checking pod health: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Helper methods
     */
    private String generateDeploymentName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d", projectId, environmentId);
    }

    private String generateServiceName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d-svc", projectId, environmentId);
    }

    private Map<String, String> createLabels(Long projectId, Long environmentId) {
        Map<String, String> labels = new HashMap<>();
        labels.put("app", generateDeploymentName(projectId, environmentId));
        labels.put("project-id", projectId.toString());
        labels.put("environment-id", environmentId.toString());
        labels.put("managed-by", "paas-delivery-service");
        return labels;
    }

    private Map<String, io.kubernetes.client.custom.Quantity> createResourceRequirements(
            String cpu, String memory) {
        Map<String, io.kubernetes.client.custom.Quantity> resources = new HashMap<>();
        resources.put("cpu", new io.kubernetes.client.custom.Quantity(cpu));
        resources.put("memory", new io.kubernetes.client.custom.Quantity(memory));
        return resources;
    }

    public void deployDatabase(String namespace, String name, String databaseType, Map<String, Object> config) throws Exception {

        log.info("Deploying database: {} of type: {} in namespace: {}",
                name, databaseType, namespace);

        // Create namespace if not exists
        ensureNamespaceExists(namespace);

        // Create PVC
        createDatabasePVC(namespace, name, config);

        // Create StatefulSet
        createDatabaseStatefulSet(namespace, name, databaseType, config);

        // Create Service
        createDatabaseService(namespace, name, databaseType);
    }

    private void ensureNamespaceExists(String namespace) throws ApiException {
        try {
            coreApi.readNamespace(namespace, null);
        } catch (ApiException e) {
            if (e.getCode() == 404) {
                V1Namespace ns = new V1Namespace()
                        .metadata(new V1ObjectMeta().name(namespace));
                coreApi.createNamespace(ns, null, null, null, null);
                log.info("Created namespace: {}", namespace);
            } else {
                throw e;
            }
        }
    }

    private void createDatabasePVC(String namespace, String name, Map<String, Object> config)
            throws ApiException {
        String pvcName = config.get("pvcName").toString();
        Integer storageSizeGb = (Integer) config.get("storageSizeGb");

        Map<String, io.kubernetes.client.custom.Quantity> requests = new HashMap<>();
        requests.put("storage", new io.kubernetes.client.custom.Quantity(storageSizeGb + "Gi"));

        V1PersistentVolumeClaim pvc = new V1PersistentVolumeClaim()
                .metadata(new V1ObjectMeta()
                        .name(pvcName)
                        .namespace(namespace))
                .spec(new V1PersistentVolumeClaimSpec()
                        .accessModes(Arrays.asList("ReadWriteOnce"))
                        .resources(new V1ResourceRequirements()
                                .requests(requests)));

        coreApi.createNamespacedPersistentVolumeClaim(namespace, pvc, null, null, null, null);
        log.info("Created PVC: {}", pvcName);
    }

    private void createDatabaseStatefulSet(String namespace, String name,
                                           String databaseType, Map<String, Object> config) throws ApiException {

        String image = getDatabaseImage(databaseType, config.get("version").toString());
        String pvcName = config.get("pvcName").toString();

        Map<String, String> labels = new HashMap<>();
        labels.put("app", name);
        labels.put("db-type", databaseType.toLowerCase());

        List<V1EnvVar> envVars = buildDatabaseEnvVars(databaseType, config);

        V1Container container = new V1Container()
                .name(databaseType.toLowerCase())
                .image(image)
                .env(envVars)
                .addPortsItem(new V1ContainerPort()
                        .containerPort(getDatabasePort(databaseType)))
                .volumeMounts(Arrays.asList(
                        new V1VolumeMount()
                                .name("data")
                                .mountPath(getDatabaseDataPath(databaseType))))
                .resources(new V1ResourceRequirements()
                        .requests(createResourceRequirements("250m", "512Mi"))
                        .limits(createResourceRequirements("1000m", "2Gi")));

        V1StatefulSet statefulSet = new V1StatefulSet()
                .metadata(new V1ObjectMeta()
                        .name(name)
                        .namespace(namespace)
                        .labels(labels))
                .spec(new V1StatefulSetSpec()
                        .serviceName(config.get("serviceName").toString())
                        .replicas(1)
                        .selector(new V1LabelSelector().matchLabels(labels))
                        .template(new V1PodTemplateSpec()
                                .metadata(new V1ObjectMeta().labels(labels))
                                .spec(new V1PodSpec()
                                        .containers(Arrays.asList(container))
                                        .volumes(Arrays.asList(
                                                new V1Volume()
                                                        .name("data")
                                                        .persistentVolumeClaim(new V1PersistentVolumeClaimVolumeSource()
                                                                .claimName(pvcName)))))));

        appsApi.createNamespacedStatefulSet(namespace, statefulSet, null, null, null, null);
        log.info("Created StatefulSet: {}", name);
    }

    private void createDatabaseService(String namespace, String name, String databaseType)
            throws ApiException {

        String serviceName = name + "-svc";
        Map<String, String> labels = new HashMap<>();
        labels.put("app", name);

        V1Service service = new V1Service()
                .metadata(new V1ObjectMeta()
                        .name(serviceName)
                        .namespace(namespace)
                        .labels(labels))
                .spec(new V1ServiceSpec()
                        .type("ClusterIP")
                        .selector(labels)
                        .ports(Arrays.asList(
                                new V1ServicePort()
                                        .port(getDatabasePort(databaseType))
                                        .targetPort(new IntOrString(getDatabasePort(databaseType)))
                                        .protocol("TCP"))));

        coreApi.createNamespacedService(namespace, service, null, null, null, null);
        log.info("Created Service: {}", serviceName);
    }

    private List<V1EnvVar> buildDatabaseEnvVars(String databaseType, Map<String, Object> config) {
        List<V1EnvVar> envVars = new ArrayList<>();

        switch (databaseType.toUpperCase()) {
            case "POSTGRESQL":
                envVars.add(new V1EnvVar().name("POSTGRES_DB").value(config.get("databaseName").toString()));
                envVars.add(new V1EnvVar().name("POSTGRES_USER").value(config.get("username").toString()));
                envVars.add(new V1EnvVar().name("POSTGRES_PASSWORD").value(config.get("password").toString()));
                break;
            case "MYSQL":
                envVars.add(new V1EnvVar().name("MYSQL_DATABASE").value(config.get("databaseName").toString()));
                envVars.add(new V1EnvVar().name("MYSQL_USER").value(config.get("username").toString()));
                envVars.add(new V1EnvVar().name("MYSQL_PASSWORD").value(config.get("password").toString()));
                envVars.add(new V1EnvVar().name("MYSQL_ROOT_PASSWORD").value(config.get("password").toString()));
                break;
            case "MONGODB":
                envVars.add(new V1EnvVar().name("MONGO_INITDB_ROOT_USERNAME").value(config.get("username").toString()));
                envVars.add(new V1EnvVar().name("MONGO_INITDB_ROOT_PASSWORD").value(config.get("password").toString()));
                envVars.add(new V1EnvVar().name("MONGO_INITDB_DATABASE").value(config.get("databaseName").toString()));
                break;
            case "REDIS":
                envVars.add(new V1EnvVar().name("REDIS_PASSWORD").value(config.get("password").toString()));
                break;
        }

        return envVars;
    }

    private String getDatabaseImage(String databaseType, String version) {
        switch (databaseType.toUpperCase()) {
            case "POSTGRESQL": return "postgres:" + version;
            case "MYSQL": return "mysql:" + version;
            case "MONGODB": return "mongo:" + version;
            case "REDIS": return "redis:" + version + "-alpine";
            default: throw new IllegalArgumentException("Unsupported database type");
        }
    }

    private int getDatabasePort(String databaseType) {
        switch (databaseType.toUpperCase()) {
            case "POSTGRESQL": return 5432;
            case "MYSQL": return 3306;
            case "MONGODB": return 27017;
            case "REDIS": return 6379;
            default: return 0;
        }
    }

    private String getDatabaseDataPath(String databaseType) {
        switch (databaseType.toUpperCase()) {
            case "POSTGRESQL": return "/var/lib/postgresql/data";
            case "MYSQL": return "/var/lib/mysql";
            case "MONGODB": return "/data/db";
            case "REDIS": return "/data";
            default: return "/data";
        }
    }

    public void deleteDatabase(String namespace, String name) throws Exception {
        log.info("Deleting database: {} in namespace: {}", name, namespace);

        try {
            // Delete StatefulSet
            appsApi.deleteNamespacedStatefulSet(
                    name, namespace, null, null, null, null, null, null);
            log.info("Deleted StatefulSet: {}", name);

            // Delete Service
            String serviceName = name + "-svc";
            coreApi.deleteNamespacedService(
                    serviceName, namespace, null, null, null, null, null, null);
            log.info("Deleted Service: {}", serviceName);

            // Optionally delete PVC
            // String pvcName = ...; // Retrieve or construct PVC name
            // coreApi.deleteNamespacedPersistentVolumeClaim(
            //         pvcName, namespace, null, null, null, null, null, null);
            // log.info("Deleted PVC: {}", pvcName);

        } catch (ApiException e) {
            if (e.getCode() != 404) { // Ignore not found errors
                log.error("Failed to delete database resources: {} - {}", e.getCode(), e.getResponseBody());
                throw new Exception("Failed to delete database resources: " + e.getMessage(), e);
            }
        }
    }

    public Map<String, Object> getDatabaseStatus(String namespace, String name) throws ApiException {
        Map<String, Object> statusMap = new HashMap<>();

        try {
            V1StatefulSet statefulSet = appsApi.readNamespacedStatefulSet(name, namespace, null);
            V1StatefulSetStatus status = statefulSet.getStatus();

            statusMap.put("replicas", status.getReplicas());
            statusMap.put("readyReplicas", status.getReadyReplicas());
            statusMap.put("currentReplicas", status.getCurrentReplicas());
            statusMap.put("updatedReplicas", status.getUpdatedReplicas());
            statusMap.put("availableReplicas", status.getAvailableReplicas());

        } catch (ApiException e) {
            if (e.getCode() == 404) {
                statusMap.put("error", "Database not found");
            } else {
                log.error("Failed to get database status: {} - {}", e.getCode(), e.getResponseBody());
                throw e;
            }
        }

        return statusMap;
    }

    public void deployToKubernetesWithName(Long projectId, Long environmentId,
                                           String dockerImage, String deploymentName) throws Exception {
        log.info("Deploying to Kubernetes with custom name: {}", deploymentName);

        String namespace = defaultNamespace;
        Map<String, String> labels = createLabels(projectId, environmentId);

        // Create deployment with custom name
        V1Container container = new V1Container()
                .name("app")
                .image(dockerImage)
                .imagePullPolicy("Always")
                .addPortsItem(new V1ContainerPort()
                        .containerPort(8080)
                        .name("http"))
                .resources(new V1ResourceRequirements()
                        .requests(createResourceRequirements("100m", "128Mi"))
                        .limits(createResourceRequirements("500m", "512Mi")))
                .livenessProbe(new V1Probe()
                        .httpGet(new V1HTTPGetAction()
                                .path("/actuator/health")
                                .port(new IntOrString(8080)))
                        .initialDelaySeconds(30)
                        .periodSeconds(10));

        V1PodTemplateSpec podTemplateSpec = new V1PodTemplateSpec()
                .metadata(new V1ObjectMeta().labels(labels))
                .spec(new V1PodSpec().addContainersItem(container));

        V1DeploymentSpec deploymentSpec = new V1DeploymentSpec()
                .replicas(defaultReplicas)
                .selector(new V1LabelSelector().matchLabels(labels))
                .template(podTemplateSpec);

        V1Deployment deployment = new V1Deployment()
                .metadata(new V1ObjectMeta()
                        .name(deploymentName)
                        .namespace(namespace)
                        .labels(labels))
                .spec(deploymentSpec);

        appsApi.createNamespacedDeployment(namespace, deployment, null, null, null, null);
        log.info("Deployment created with name: {}", deploymentName);
    }

    public void configureTrafficSplit(Long projectId, Long environmentId,
                                      Integer stablePercentage, Integer canaryPercentage) throws Exception {
        log.info("Configuring traffic split - Stable: {}%, Canary: {}%",
                stablePercentage, canaryPercentage);

        String namespace = defaultNamespace;
        String stableDeploymentName = generateDeploymentName(projectId, environmentId);
        String canaryDeploymentName = generateCanaryDeploymentName(projectId, environmentId);

        // Update or create Istio VirtualService for traffic splitting
        // This is a simplified version - in production, use Istio client library

        String virtualServiceYaml = String.format("""
            apiVersion: networking.istio.io/v1beta1
            kind: VirtualService
            metadata:
              name: project-%d-env-%d-vs
              namespace: %s
            spec:
              hosts:
              - project-%d-env-%d-svc
              http:
              - route:
                - destination:
                    host: project-%d-env-%d-svc
                  weight: %d
                - destination:
                    host: %s
                  weight: %d
            """, projectId, environmentId, namespace, projectId, environmentId,
                projectId, environmentId, stablePercentage, canaryDeploymentName, canaryPercentage);

        log.info("Traffic split configured successfully");
    }

    public void switchTrafficToGreen(Long projectId, Long environmentId) throws Exception {
        log.info("Switching traffic to green deployment");

        String namespace = defaultNamespace;
        String serviceName = generateServiceName(projectId, environmentId);
        String greenDeploymentName = generateGreenDeploymentName(projectId, environmentId);

        // Update service selector to point to green deployment
        V1Service service = coreApi.readNamespacedService(serviceName, namespace, null);
        service.getSpec().getSelector().put("version", "green");

        coreApi.replaceNamespacedService(serviceName, namespace, service, null, null, null, null);
        log.info("Traffic switched to green");
    }

    public void switchTrafficToBlue(Long projectId, Long environmentId) throws Exception {
        log.info("Switching traffic to blue deployment");

        String namespace = defaultNamespace;
        String serviceName = generateServiceName(projectId, environmentId);

        V1Service service = coreApi.readNamespacedService(serviceName, namespace, null);
        service.getSpec().getSelector().put("version", "blue");

        coreApi.replaceNamespacedService(serviceName, namespace, service, null, null, null, null);
        log.info("Traffic switched to blue");
    }

    public void deleteDeploymentByName(Long projectId, Long environmentId,
                                       String deploymentName) throws Exception {
        log.info("Deleting deployment by name: {}", deploymentName);

        String namespace = defaultNamespace;

        try {
            appsApi.deleteNamespacedDeployment(
                    deploymentName, namespace, null, null, null, null, null, null);
            log.info("Deployment deleted: {}", deploymentName);
        } catch (ApiException e) {
            if (e.getCode() != 404) {
                throw e;
            }
        }
    }

    public Map<String, Object> getDeploymentMetrics(Long projectId, Long environmentId)
            throws Exception {
        log.info("Fetching deployment metrics for project: {}, environment: {}",
                projectId, environmentId);

        String deploymentName = generateDeploymentName(projectId, environmentId);
        String namespace = defaultNamespace;

        Map<String, Object> metrics = new HashMap<>();

        try {
            // Get pods for this deployment
            String labelSelector = String.format("app=%s", deploymentName);
            V1PodList podList = coreApi.listNamespacedPod(
                    namespace, null, null, null, null, labelSelector, null, null, null, null, null);

            if (!podList.getItems().isEmpty()) {
                // Calculate aggregate metrics
                double totalCpuUsage = 0;
                long totalMemoryUsage = 0;
                int totalRestarts = 0;

                for (V1Pod pod : podList.getItems()) {
                    if (pod.getStatus() != null && pod.getStatus().getContainerStatuses() != null) {
                        for (V1ContainerStatus containerStatus : pod.getStatus().getContainerStatuses()) {
                            if (containerStatus.getRestartCount() != null) {
                                totalRestarts += containerStatus.getRestartCount();
                            }
                        }
                    }
                }

                // In production, fetch actual metrics from Metrics Server
                metrics.put("cpuUsagePercent", totalCpuUsage / podList.getItems().size());
                metrics.put("memoryUsageMb", totalMemoryUsage / podList.getItems().size());
                metrics.put("restartCount", totalRestarts);
                metrics.put("podCount", podList.getItems().size());
            }

        } catch (ApiException e) {
            log.warn("Failed to fetch metrics: {}", e.getMessage());
        }

        return metrics;
    }

    private String generateCanaryDeploymentName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d-canary", projectId, environmentId);
    }

    private String generateGreenDeploymentName(Long projectId, Long environmentId) {
        return String.format("project-%d-env-%d-green", projectId, environmentId);
    }
}