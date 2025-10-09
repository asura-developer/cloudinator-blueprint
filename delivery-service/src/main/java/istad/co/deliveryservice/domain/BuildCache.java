package istad.co.deliveryservice.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "build_cache", indexes = {
        @Index(name = "idx_cache_project", columnList = "project_id"),
        @Index(name = "idx_cache_hash", columnList = "cache_hash")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BuildCache {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "cache_hash", nullable = false)
    private String cacheHash;  // Hash of dependencies/package files

    @Column(name = "cache_type")
    private String cacheType;  // DEPENDENCIES, DOCKER_LAYER, BUILD_OUTPUT

    @Column(name = "cache_location")
    private String cacheLocation;  // Path or URL

    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Column(name = "last_used")
    private LocalDateTime lastUsed;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        lastUsed = LocalDateTime.now();
    }
}

