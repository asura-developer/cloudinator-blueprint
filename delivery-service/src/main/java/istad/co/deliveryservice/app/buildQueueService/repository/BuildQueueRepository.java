package istad.co.deliveryservice.app.buildQueueService.repository;

import istad.co.deliveryservice.domain.BuildQueueEntry;
import istad.co.deliveryservice.domain.status.BuildQueueStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BuildQueueRepository extends JpaRepository<BuildQueueEntry, Long> {

    List<BuildQueueEntry> findByStatus(BuildQueueStatus status);

    List<BuildQueueEntry> findByDeploymentId(Long deploymentId);
}
