package istad.co.deliveryservice.app.stategyDeployment.service;

import istad.co.deliveryservice.app.stategyDeployment.dto.CreateStrategyRequest;
import istad.co.deliveryservice.app.stategyDeployment.dto.DeploymentStrategyDTO;
import istad.co.deliveryservice.app.stategyDeployment.repository.DeploymentStrategyRepository;
import istad.co.deliveryservice.domain.DeploymentStrategy;
import istad.co.deliveryservice.domain.status.StrategyType;
import istad.co.deliveryservice.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeploymentStrategyService {

    private final DeploymentStrategyRepository strategyRepository;

    @Transactional
    public DeploymentStrategyDTO createStrategy(CreateStrategyRequest request) {
        log.info("Creating deployment strategy for project: {}, type: {}",
                request.getProjectId(), request.getStrategyType());

        DeploymentStrategy strategy = DeploymentStrategy.builder()
                .projectId(request.getProjectId())
                .environmentId(request.getEnvironmentId())
                .strategyType(request.getStrategyType())
                .isDefault(request.getIsDefault())
                .blueGreenSwitchMode(request.getBlueGreenSwitchMode())
                .canaryPercentage(request.getCanaryPercentage())
                .canaryIncrement(request.getCanaryIncrement())
                .canaryDurationMinutes(request.getCanaryDurationMinutes())
                .autoPromote(request.getAutoPromote())
                .autoRollback(request.getAutoRollback())
                .healthCheckPath(request.getHealthCheckPath())
                .successThreshold(request.getSuccessThreshold())
                .failureThreshold(request.getFailureThreshold())
                .errorRateThreshold(request.getErrorRateThreshold())
                .responseTimeThresholdMs(request.getResponseTimeThresholdMs())
                .build();

        strategy = strategyRepository.save(strategy);

        log.info("Deployment strategy created: {}", strategy.getId());

        return mapToDTO(strategy);
    }

    @Transactional(readOnly = true)
    public DeploymentStrategyDTO getProjectStrategy(Long projectId, Long environmentId) {
        DeploymentStrategy strategy = strategyRepository
                .findByProjectIdAndEnvironmentId(projectId, environmentId)
                .orElse(createDefaultStrategy(projectId, environmentId));

        return mapToDTO(strategy);
    }

    private DeploymentStrategy createDefaultStrategy(Long projectId, Long environmentId) {
        return DeploymentStrategy.builder()
                .projectId(projectId)
                .environmentId(environmentId)
                .strategyType(StrategyType.ROLLING)
                .isDefault(true)
                .autoRollback(true)
                .healthCheckPath("/actuator/health")
                .successThreshold(3)
                .failureThreshold(2)
                .errorRateThreshold(5.0)
                .responseTimeThresholdMs(1000)
                .build();
    }

    private DeploymentStrategyDTO mapToDTO(DeploymentStrategy strategy) {
        return DeploymentStrategyDTO.builder()
                .id(strategy.getId())
                .projectId(strategy.getProjectId())
                .environmentId(strategy.getEnvironmentId())
                .strategyType(strategy.getStrategyType())
                .isDefault(strategy.getIsDefault())
                .canaryPercentage(strategy.getCanaryPercentage())
                .canaryIncrement(strategy.getCanaryIncrement())
                .canaryDurationMinutes(strategy.getCanaryDurationMinutes())
                .autoPromote(strategy.getAutoPromote())
                .autoRollback(strategy.getAutoRollback())
                .build();
    }

    @Transactional
    public DeploymentStrategyDTO updateStrategy(Long id, CreateStrategyRequest request) {
        log.info("Updating deployment strategy: {}", id);

        DeploymentStrategy strategy = strategyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Strategy not found"));

        strategy.setStrategyType(request.getStrategyType());
        strategy.setIsDefault(request.getIsDefault());
        strategy.setBlueGreenSwitchMode(request.getBlueGreenSwitchMode());
        strategy.setCanaryPercentage(request.getCanaryPercentage());
        strategy.setCanaryIncrement(request.getCanaryIncrement());
        strategy.setCanaryDurationMinutes(request.getCanaryDurationMinutes());
        strategy.setAutoPromote(request.getAutoPromote());
        strategy.setAutoRollback(request.getAutoRollback());
        strategy.setHealthCheckPath(request.getHealthCheckPath());
        strategy.setSuccessThreshold(request.getSuccessThreshold());
        strategy.setFailureThreshold(request.getFailureThreshold());
        strategy.setErrorRateThreshold(request.getErrorRateThreshold());
        strategy.setResponseTimeThresholdMs(request.getResponseTimeThresholdMs());

        strategy = strategyRepository.save(strategy);

        return mapToDTO(strategy);
    }

    @Transactional
    public void deleteStrategy(Long id) {
        log.info("Deleting deployment strategy: {}", id);
        strategyRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<DeploymentStrategyDTO> getProjectStrategies(Long projectId) {
        return strategyRepository.findByProjectId(projectId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

}
