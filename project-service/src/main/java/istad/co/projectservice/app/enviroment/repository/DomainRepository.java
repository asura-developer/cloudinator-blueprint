package istad.co.projectservice.app.enviroment.repository;

import istad.co.projectservice.domain.Domain;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DomainRepository extends JpaRepository<Domain, Long> {

    List<Domain> findByProjectId(Long projectId);

    Optional<Domain> findByDomain(String domain);

    Boolean existsByDomain(String domain);
}

