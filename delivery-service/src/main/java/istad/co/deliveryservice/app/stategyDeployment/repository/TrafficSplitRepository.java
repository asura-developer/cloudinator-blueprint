package istad.co.deliveryservice.app.stategyDeployment.repository;

import istad.co.deliveryservice.domain.TrafficSplit;
import istad.co.deliveryservice.domain.status.SplitType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TrafficSplitRepository extends JpaRepository<TrafficSplit, Long> {

    Optional<TrafficSplit> findByProjectIdAndEnvironmentIdAndIsActive(
            Long projectId, Long environmentId, Boolean isActive);

    List<TrafficSplit> findByIsActiveAndSplitTypeAndNextIncrementAtBefore(
            Boolean isActive, SplitType splitType, LocalDateTime nextIncrementAt);

    List<TrafficSplit> findByProjectIdOrderByCreatedAtDesc(Long projectId);
}

