package istad.co.deliveryservice.app.stategyDeployment.repository;

import istad.co.deliveryservice.domain.DeploymentStrategy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeploymentStrategyRepository extends JpaRepository<DeploymentStrategy, Long> {

    Optional<DeploymentStrategy> findByProjectIdAndEnvironmentId(
            Long projectId, Long environmentId);

    List<DeploymentStrategy> findByProjectId(Long projectId);

    Optional<DeploymentStrategy> findByProjectIdAndIsDefault(Long projectId, Boolean isDefault);
}

