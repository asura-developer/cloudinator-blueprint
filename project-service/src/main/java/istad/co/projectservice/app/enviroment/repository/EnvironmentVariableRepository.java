package istad.co.projectservice.app.enviroment.repository;

import istad.co.projectservice.domain.EnvironmentVariable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnvironmentVariableRepository extends JpaRepository<EnvironmentVariable, Long> {

    List<EnvironmentVariable> findByProjectId(Long projectId);

    List<EnvironmentVariable> findByProjectIdAndEnvironmentId(Long projectId, Long environmentId);

    Optional<EnvironmentVariable> findByProjectIdAndKeyAndEnvironmentIdIsNull(Long projectId, String key);

    Optional<EnvironmentVariable> findByProjectIdAndKeyAndEnvironmentId(Long projectId, String key, Long environmentId);
}

