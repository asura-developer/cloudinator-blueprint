package istad.co.deliveryservice.app.preview.repository;

import istad.co.deliveryservice.domain.PreviewDeployment;
import istad.co.deliveryservice.domain.status.PreviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PreviewDeploymentRepository extends JpaRepository<PreviewDeployment, Long> {

    Optional<PreviewDeployment> findByProjectIdAndBranchNameAndStatusNot(
            Long projectId, String branchName, PreviewStatus status);

    List<PreviewDeployment> findByProjectIdAndStatusNot(Long projectId, PreviewStatus status);

    List<PreviewDeployment> findByStatusAndExpiresAtBefore(
            PreviewStatus status, LocalDateTime expiresAt);

    @Query("SELECT p FROM PreviewDeployment p WHERE p.projectId = :projectId " +
            "AND p.pullRequestNumber = :prNumber AND p.status != 'DELETED'")
    Optional<PreviewDeployment> findByProjectAndPullRequest(
            @Param("projectId") Long projectId,
            @Param("prNumber") Integer pullRequestNumber);
}
