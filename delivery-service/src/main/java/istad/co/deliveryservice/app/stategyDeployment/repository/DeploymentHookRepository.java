package istad.co.deliveryservice.app.stategyDeployment.repository;

import istad.co.deliveryservice.domain.DeploymentHook;
import istad.co.deliveryservice.domain.status.HookTrigger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeploymentHookRepository extends JpaRepository<DeploymentHook, Long> {

    List<DeploymentHook> findByProjectIdAndTriggerAndEnabled(
            Long projectId, HookTrigger trigger, Boolean enabled);

    List<DeploymentHook> findByProjectId(Long projectId);
}
