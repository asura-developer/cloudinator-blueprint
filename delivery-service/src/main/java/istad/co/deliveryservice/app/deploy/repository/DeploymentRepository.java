package istad.co.deliveryservice.app.deploy.repository;

import istad.co.deliveryservice.domain.Deployment;
import istad.co.deliveryservice.domain.status.DeploymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeploymentRepository extends JpaRepository<Deployment, Long> {

    Page<Deployment> findByProjectIdOrderByCreatedAtDesc(Long projectId, Pageable pageable);

    List<Deployment> findByProjectIdAndStatusOrderByCreatedAtDesc(Long projectId, DeploymentStatus status);

    Optional<Deployment> findFirstByProjectIdAndEnvironmentIdAndStatusOrderByCreatedAtDesc(
            Long projectId, Long environmentId, DeploymentStatus status);

    List<Deployment> findByStatusIn(List<DeploymentStatus> statuses);

    @Query("SELECT COUNT(d) FROM Deployment d WHERE d.projectId = :projectId " +
            "AND d.createdAt >= :startDate")
    Long countDeploymentsInPeriod(@Param("projectId") Long projectId,
                                  @Param("startDate") LocalDateTime startDate);

    List<Deployment> findByProjectIdAndCreatedAtBetween(
            Long projectId, LocalDateTime startDate, LocalDateTime endDate);
}

