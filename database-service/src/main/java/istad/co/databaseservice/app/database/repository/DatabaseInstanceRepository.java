package istad.co.databaseservice.app.database.repository;

import istad.co.databaseservice.domain.DatabaseInstance;
import istad.co.databaseservice.domain.status.DatabaseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface DatabaseInstanceRepository extends JpaRepository<DatabaseInstance, Long> {

    Page<DatabaseInstance> findByProjectIdOrderByCreatedAtDesc(Long projectId, Pageable pageable);

    List<DatabaseInstance> findByProjectIdAndStatus(Long projectId, DatabaseStatus status);

    Optional<DatabaseInstance> findByProjectIdAndName(Long projectId, String name);

    List<DatabaseInstance> findByStatus(DatabaseStatus status);

    boolean existsByProjectIdAndName(Long projectId, String name);
}
