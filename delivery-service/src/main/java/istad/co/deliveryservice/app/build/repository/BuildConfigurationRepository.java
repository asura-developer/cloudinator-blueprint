package istad.co.deliveryservice.app.build.repository;

import istad.co.deliveryservice.domain.BuildConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BuildConfigurationRepository extends JpaRepository<BuildConfiguration, Long> {

    Optional<BuildConfiguration> findByProjectId(Long projectId);
}
