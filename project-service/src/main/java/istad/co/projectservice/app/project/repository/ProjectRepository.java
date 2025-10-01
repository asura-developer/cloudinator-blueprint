package istad.co.projectservice.app.project.repository;

import istad.co.projectservice.domain.Project;
import istad.co.projectservice.domain.status.ProjectStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    Optional<Project> findBySlug(String slug);

    List<Project> findByUserIdAndStatus(Long userId, ProjectStatus status);

    Page<Project> findByUserIdAndStatus(Long userId, ProjectStatus status, Pageable pageable);

    List<Project> findByTeamIdAndStatus(Long teamId, ProjectStatus status);

    @Query("SELECT p FROM Project p WHERE (p.userId = :userId OR p.teamId IN :teamIds) AND p.status = :status")
    List<Project> findAllAccessibleProjects(
            @Param("userId") Long userId,
            @Param("teamIds") List<Long> teamIds,
            @Param("status") ProjectStatus status
    );

    Long countByUserIdAndStatus(Long userId, ProjectStatus status);

    Boolean existsBySlug(String slug);
}

