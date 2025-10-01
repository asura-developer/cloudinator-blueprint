package istad.co.deliveryservice.app.deploy.repository;

import istad.co.deliveryservice.domain.DeploymentStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeploymentStepRepository extends JpaRepository<DeploymentStep, Long> {

    List<DeploymentStep> findByDeploymentIdOrderByStepOrder(Long deploymentId);
}
