package istad.co.deliveryservice.app.metric;

import istad.co.deliveryservice.app.deploy.repository.DeploymentRepository;
import istad.co.deliveryservice.app.k8s.service.KubernetesService;
import istad.co.deliveryservice.app.stategyDeployment.service.DeploymentAnalyticsService;
import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.domain.status.DeploymentStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class DeploymentMetricsCollector {

    private final DeploymentAnalyticsService analyticsService;
    private final DeploymentRepository deploymentRepository;
    private final KubernetesService kubernetesService;

    @Scheduled(fixedDelay = 60000) // Every minute
    public void collectMetrics() {
        log.debug("Collecting deployment metrics");

        List<Deployment> activeDeployments = deploymentRepository
                .findByStatusIn(Arrays.asList(DeploymentStatus.READY));

        for (Deployment deployment : activeDeployments) {
            try {
                collectDeploymentMetrics(deployment);
            } catch (Exception e) {
                log.warn("Failed to collect metrics for deployment: {}",
                        deployment.getId(), e);
            }
        }
    }

    private void collectDeploymentMetrics(Deployment deployment) throws Exception {
        // Get current metrics from Kubernetes
        Map<String, Object> k8sMetrics = kubernetesService.getDeploymentMetrics(
                deployment.getProjectId(), deployment.getEnvironmentId());

        if (k8sMetrics != null && !k8sMetrics.isEmpty()) {
            // Simulate performance metrics (in production, fetch from monitoring)
            Integer avgResponseTime = (int) (Math.random() * 500 + 100);
            Double errorRate = Math.random() * 2;
            Double successRate = 100 - errorRate;

            analyticsService.updatePerformanceMetrics(
                    deployment.getId(),
                    avgResponseTime,
                    errorRate,
                    successRate
            );
        }
    }
}
