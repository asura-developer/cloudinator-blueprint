CREATE TABLE build_configurations (
                                      id BIGSERIAL PRIMARY KEY,
                                      project_id BIGINT NOT NULL UNIQUE,
                                      cache_enabled BOOLEAN DEFAULT TRUE,
                                      parallel_builds BOOLEAN DEFAULT FALSE,
                                      build_args TEXT,
                                      environment_variables TEXT,
                                      dockerfile_path VARCHAR(255) DEFAULT 'Dockerfile',
                                      docker_context VARCHAR(255) DEFAULT '.',
                                      target_stage VARCHAR(100),
                                      compress_layers BOOLEAN DEFAULT TRUE,
                                      remove_cache_after_build BOOLEAN DEFAULT FALSE,
                                      use_buildkit BOOLEAN DEFAULT TRUE,
                                      pre_build_script TEXT,
                                      post_build_script TEXT,
                                      created_at TIMESTAMP DEFAULT NOW(),
                                      updated_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_build_config_project ON build_configurations(project_id);

CREATE TABLE build_cache (
                             id BIGSERIAL PRIMARY KEY,
                             project_id BIGINT NOT NULL,
                             cache_hash VARCHAR(255) NOT NULL,
                             cache_type VARCHAR(50),
                             cache_location VARCHAR(500),
                             size_bytes BIGINT,
                             last_used TIMESTAMP DEFAULT NOW(),
                             expires_at TIMESTAMP,
                             created_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_cache_project ON build_cache(project_id);
CREATE INDEX idx_cache_hash ON build_cache(cache_hash);
CREATE INDEX idx_cache_expires ON build_cache(expires_at);

CREATE TABLE build_queue (
                             id BIGSERIAL PRIMARY KEY,
                             deployment_id BIGINT NOT NULL,
                             project_id BIGINT NOT NULL,
                             status VARCHAR(20) NOT NULL,
                             priority VARCHAR(20) NOT NULL,
                             retry_count INTEGER DEFAULT 0,
                             max_retries INTEGER DEFAULT 2,
                             started_at TIMESTAMP,
                             completed_at TIMESTAMP,
                             error_message TEXT,
                             created_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_queue_status ON build_queue(status);
CREATE INDEX idx_queue_priority ON build_queue(priority);
CREATE INDEX idx_queue_deployment ON build_queue(deployment_id);