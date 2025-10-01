package istad.co.projectservice.app.enviroment.repository;

import istad.co.projectservice.domain.Environment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnvironmentRepository extends JpaRepository<Environment, Long> {

    List<Environment> findByProjectId(Long projectId);

    Optional<Environment> findByProjectIdAndName(Long projectId, String name);

    Optional<Environment> findByProjectIdAndIsProductionTrue(Long projectId);
}

